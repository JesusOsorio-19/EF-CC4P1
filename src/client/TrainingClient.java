package client;

import core.DataProcessor;
import network.Message;
import network.SocketClient;
import utils.Config;

import java.util.ArrayList;
import java.util.List;

public class TrainingClient {

    public static void main(String[] args) {
        System.out.println("=== CLIENTE DE ENTRENAMIENTO DISTRIBUIDO ===");
        try {
            // 1. Cargar el Dataset completo
            String trainPath = Config.get("dataset.train");
            List<DataProcessor.LabeledData> fullDataset = DataProcessor.loadDataset(trainPath);
            
            System.out.println("Dataset cargado: " + fullDataset.size() + " registros.");

            // 2. Preparar la distribución (Sharding)
            int numWorkers = 3;
            int chunkSize = fullDataset.size() / numWorkers;
            
            List<Thread> threads = new ArrayList<>();
            long startTime = System.currentTimeMillis();

            // 3. FASE 1: Enviar datos y entrenar en paralelo
            System.out.println("\n=== FASE 1: ENTRENAMIENTO DISTRIBUIDO ===");
            for (int i = 1; i <= numWorkers; i++) {
                final int workerId = i;
                
                int start = (i - 1) * chunkSize;
                int end = (i == numWorkers) ? fullDataset.size() : start + chunkSize;
                
                List<DataProcessor.LabeledData> chunk = new ArrayList<>(fullDataset.subList(start, end));
                
                Thread t = new Thread(() -> {
                    sendChunkToWorker(workerId, chunk);
                });
                threads.add(t);
                t.start();
            }

            // Esperar a que todos terminen el entrenamiento
            for (Thread t : threads) {
                t.join();
            }
            
            long trainTime = System.currentTimeMillis();
            System.out.println("✓ Entrenamiento local completado en: " + (trainTime - startTime) + " ms\n");

            // 4. FASE 2: SINCRONIZACIÓN DE PESOS (NUEVO)
            System.out.println("=== FASE 2: SINCRONIZACIÓN DE PESOS ===");
            
            // 4.1 Recolectar pesos de todos los workers
            System.out.println("Recolectando pesos de todos los workers...");
            List<double[]> allWeights = new ArrayList<>();
            
            for (int i = 1; i <= numWorkers; i++) {
                double[] weights = requestWeightsFrom(i);
                if (weights != null) {
                    allWeights.add(weights);
                    System.out.println("✓ Pesos recibidos de Worker " + i + " (" + weights.length + " valores)");
                } else {
                    System.err.println("✗ Error obteniendo pesos de Worker " + i);
                }
            }

            // 4.2 Promediar pesos
            if (allWeights.size() == numWorkers) {
                System.out.println("\nPromediando pesos de " + numWorkers + " workers...");
                double[] avgWeights = averageWeights(allWeights);
                System.out.println("✓ Pesos promediados calculados");
                
                // 4.3 Distribuir pesos sincronizados a todos los workers
                System.out.println("\nDistribuyendo pesos sincronizados...");
                for (int i = 1; i <= numWorkers; i++) {
                    boolean success = sendFinalWeights(i, avgWeights);
                    if (success) {
                        System.out.println("✓ Pesos enviados a Worker " + i);
                    } else {
                        System.err.println("✗ Error enviando pesos a Worker " + i);
                    }
                }
                
                // 4.4 Guardar modelo final
                System.out.println("\nGuardando modelo final...");
                saveModelToWorker(1, "models/sentiment_model_final.bin");
                
            } else {
                System.err.println("ERROR: No se pudieron recolectar pesos de todos los workers");
            }

            long endTime = System.currentTimeMillis();
            System.out.println("\n=== ENTRENAMIENTO DISTRIBUIDO FINALIZADO ===");
            System.out.println("Tiempo total: " + (endTime - startTime) + " ms");
            System.out.println("  - Entrenamiento: " + (trainTime - startTime) + " ms");
            System.out.println("  - Sincronización: " + (endTime - trainTime) + " ms");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static void sendChunkToWorker(int workerId, List<DataProcessor.LabeledData> data) {
        String ip = Config.get("worker" + workerId + ".ip");
        int port = Config.getInt("worker" + workerId + ".port");

        System.out.println("-> Enviando " + data.size() + " registros a Worker " + workerId + " (" + ip + ":" + port + ")");

        try {
            SocketClient client = new SocketClient(ip, port);
            Message msg = new Message(Message.Type.TRAIN_DATA, data, "ClienteEntrenamiento");
            Message response = client.sendMessage(msg);
            System.out.println("<- Respuesta Worker " + workerId + ": " + response.getContent());

        } catch (Exception e) {
            System.err.println("ERROR comunicando con Worker " + workerId + ": " + e.getMessage());
        }
    }
    
    // NUEVOS MÉTODOS PARA SINCRONIZACIÓN
    
    private static double[] requestWeightsFrom(int workerId) {
        String ip = Config.get("worker" + workerId + ".ip");
        int port = Config.getInt("worker" + workerId + ".port");
        
        try {
            SocketClient client = new SocketClient(ip, port);
            Message msg = new Message(Message.Type.GET_WEIGHTS, null, "ClienteEntrenamiento");
            Message response = client.sendMessage(msg);
            
            if (response.getType() == Message.Type.WEIGHTS_RESPONSE) {
                return (double[]) response.getContent();
            }
        } catch (Exception e) {
            System.err.println("Error obteniendo pesos de Worker " + workerId + ": " + e.getMessage());
        }
        return null;
    }
    
    private static double[] averageWeights(List<double[]> allWeights) {
        int numWorkers = allWeights.size();
        int weightsLength = allWeights.get(0).length;
        
        double[] avgWeights = new double[weightsLength];
        
        // Sumar todos los pesos
        for (double[] weights : allWeights) {
            for (int i = 0; i < weightsLength; i++) {
                avgWeights[i] += weights[i];
            }
        }
        
        // Promediar
        for (int i = 0; i < weightsLength; i++) {
            avgWeights[i] /= numWorkers;
        }
        
        return avgWeights;
    }
    
    private static boolean sendFinalWeights(int workerId, double[] weights) {
        String ip = Config.get("worker" + workerId + ".ip");
        int port = Config.getInt("worker" + workerId + ".port");
        
        try {
            SocketClient client = new SocketClient(ip, port);
            Message msg = new Message(Message.Type.SET_WEIGHTS, weights, "ClienteEntrenamiento");
            Message response = client.sendMessage(msg);
            
            return response.getType() == Message.Type.WEIGHTS_UPDATE_SUCCESS;
        } catch (Exception e) {
            System.err.println("Error enviando pesos a Worker " + workerId + ": " + e.getMessage());
            return false;
        }
    }
    
    private static void saveModelToWorker(int workerId, String modelPath) {
        String ip = Config.get("worker" + workerId + ".ip");
        int port = Config.getInt("worker" + workerId + ".port");
        
        try {
            SocketClient client = new SocketClient(ip, port);
            Message msg = new Message(Message.Type.SAVE_MODEL, modelPath, "ClienteEntrenamiento");
            Message response = client.sendMessage(msg);
            
            System.out.println(response.getContent());
        } catch (Exception e) {
            System.err.println("Error guardando modelo: " + e.getMessage());
        }
    }
}