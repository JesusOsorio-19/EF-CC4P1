package client;

import network.Message;
import network.SocketClient;
import utils.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

public class LoadTestClient {
    
    private static final String[] TEST_PHRASES = {
        "esta película es excelente y fantástica",
        "servicio horrible y terrible",
        "comida deliciosa y perfecta",
        "producto malo y deficiente",
        "lugar hermoso y agradable",
        "experiencia pésima y decepcionante",
        "hotel limpio y cómodo",
        "habitación sucia y desagradable",
        "atención genial y rápida",
        "trato horrible y lento",
        "diseño perfecto y moderno",
        "interfaz confusa y mala",
        "ambiente acogedor y bonito",
        "atmósfera aburrida y fea",
        "precio justo y bueno",
        "costo excesivo e inaceptable",
        "calidad superior y excelente",
        "material inferior y pobre",
        "rendimiento óptimo y eficiente",
        "funcionamiento deficiente y malo"
    };
    
    private static AtomicInteger successCount = new AtomicInteger(0);
    private static AtomicInteger errorCount = new AtomicInteger(0);
    private static List<Long> responseTimes = new ArrayList<>();
    
    public static void main(String[] args) {
        int numRequests = 1000;
        int numThreads = 10; // 10 clientes concurrentes
        
        if (args.length > 0) {
            numRequests = Integer.parseInt(args[0]);
        }
        if (args.length > 1) {
            numThreads = Integer.parseInt(args[1]);
        }
        
        System.out.println("===== TEST DE CARGA - SISTEMA DISTRIBUIDO =====");
        System.out.println("Total requests: " + numRequests);
        System.out.println("Clientes concurrentes: " + numThreads);
        System.out.println();
        
        long startTime = System.currentTimeMillis();
        
        // Crear threads para requests concurrentes
        List<Thread> threads = new ArrayList<>();
        int requestsPerThread = numRequests / numThreads;
        
        for (int i = 0; i < numThreads; i++) {
            final int threadId = i;
            final int start = i * requestsPerThread;
            final int end = (i == numThreads - 1) ? numRequests : start + requestsPerThread;
            
            Thread t = new Thread(() -> {
                runLoadTest(threadId, start, end);
            });
            threads.add(t);
            t.start();
        }
        
        // Esperar a que todos terminen
        for (Thread t : threads) {
            try {
                t.join();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
        
        long endTime = System.currentTimeMillis();
        long totalTime = endTime - startTime;
        
        // Mostrar resultados
        printResults(numRequests, totalTime);
    }
    
    private static void runLoadTest(int threadId, int start, int end) {
        Random random = new Random();
        
        for (int i = start; i < end; i++) {
            try {
                // Seleccionar frase aleatoria
                String phrase = TEST_PHRASES[random.nextInt(TEST_PHRASES.length)];
                
                // Encontrar líder
                int leaderId = findLeader();
                if (leaderId == -1) {
                    errorCount.incrementAndGet();
                    continue;
                }
                
                // Enviar request
                long reqStart = System.currentTimeMillis();
                boolean success = sendPredictRequest(leaderId, phrase);
                long reqEnd = System.currentTimeMillis();
                
                if (success) {
                    successCount.incrementAndGet();
                    synchronized (responseTimes) {
                        responseTimes.add(reqEnd - reqStart);
                    }
                } else {
                    errorCount.incrementAndGet();
                }
                
                // Mostrar progreso cada 50 requests
                if ((i - start) % 50 == 0) {
                    System.out.println("Thread " + threadId + ": " + (i - start) + "/" + (end - start) + " completado");
                }
                
                // Pequeña pausa para no saturar
                Thread.sleep(10);
                
            } catch (Exception e) {
                errorCount.incrementAndGet();
            }
        }
    }
    
    private static int findLeader() {
        // Intentar con los 3 workers
        for (int i = 1; i <= 3; i++) {
            try {
                String ip = Config.get("worker" + i + ".ip");
                int port = Config.getInt("worker" + i + ".port");
                
                // Hacer ping simple
                SocketClient client = new SocketClient(ip, port);
                return i; // Si conecta, asumimos que está vivo
                
            } catch (Exception e) {
                // Worker no disponible, probar siguiente
            }
        }
        return -1;
    }
    
    private static boolean sendPredictRequest(int workerId, String phrase) {
        try {
            String ip = Config.get("worker" + workerId + ".ip");
            int port = Config.getInt("worker" + workerId + ".port");
            
            SocketClient client = new SocketClient(ip, port);
            Message request = new Message(Message.Type.PREDICT_REQUEST, phrase, "LoadTest");
            Message response = client.sendMessage(request);
            
            return response.getType() == Message.Type.PREDICT_RESPONSE;
            
        } catch (Exception e) {
            return false;
        }
    }
    
    private static void printResults(int totalRequests, long totalTime) {
        System.out.println("===== RESULTADOS FINALES =====");
        
        int success = successCount.get();
        int errors = errorCount.get();
        double successRate = (success * 100.0) / totalRequests;
        double throughput = (success * 1000.0) / totalTime;
        
        System.out.println("Requests exitosos:  " + success + " (" + String.format("%.2f", successRate) + "%)");
        System.out.println("Requests fallidos:  " + errors);
        System.out.println("Tiempo total:       " + totalTime + " ms");
        System.out.println("Throughput:         " + String.format("%.2f", throughput) + " req/s");
        
        if (!responseTimes.isEmpty()) {
            // Calcular estadísticas de latencia
            synchronized (responseTimes) {
                responseTimes.sort(Long::compareTo);
                
                long min = responseTimes.get(0);
                long max = responseTimes.get(responseTimes.size() - 1);
                long p50 = responseTimes.get(responseTimes.size() / 2);
                long p95 = responseTimes.get((int)(responseTimes.size() * 0.95));
                long p99 = responseTimes.get((int)(responseTimes.size() * 0.99));
                
                double avg = responseTimes.stream().mapToLong(Long::longValue).average().orElse(0);
                
                System.out.println("\nLATENCIAS:");
                System.out.println("   Mínima:    " + min + " ms");
                System.out.println("   Promedio:  " + String.format("%.2f", avg) + " ms");
                System.out.println("   P50:       " + p50 + " ms");
                System.out.println("   P95:       " + p95 + " ms");
                System.out.println("   P99:       " + p99 + " ms");
                System.out.println("   Máxima:    " + max + " ms");
            }
        }
        
        System.out.println("\n" + (successRate >= 95 ? "TEST APROBADO" : "TEST CON ERRORES"));
    }
}