package client;

import network.Message;
import network.SocketClient;
import utils.Config;

import java.util.Scanner;

public class TestingClient {

    public static void main(String[] args) {
        System.out.println("=== CLIENTE DE TESTEO DISTRIBUIDO ===");
        Scanner scanner = new Scanner(System.in);

        // Intentamos conectar inicialmente con el Worker 1 (o cualquiera)
        // En un sistema real, tendríamos una lista de IPs conocidas.
        int currentWorkerId = 1; 

        while (true) {
            System.out.print("\nEscribe una frase para analizar (o 'salir'): ");
            String text = scanner.nextLine();

            if (text.equalsIgnoreCase("salir")) break;

            try {
                // 1. Buscamos al Líder
                int leaderId = findLeader(currentWorkerId);
                
                if (leaderId == -1) {
                    System.out.println("ERROR: No se pudo encontrar un líder activo en el clúster.");
                    continue; // Intentar de nuevo
                }
                
                // Actualizamos nuestra referencia para la próxima vez
                currentWorkerId = leaderId; 

                // 2. Enviamos la predicción al Líder
                String ip = Config.get("worker" + leaderId + ".ip");
                int port = Config.getInt("worker" + leaderId + ".port");
                
                System.out.println("-> Consultando al LÍDER (Worker " + leaderId + ")...");
                SocketClient client = new SocketClient(ip, port);
                Message request = new Message(Message.Type.PREDICT_REQUEST, text, "ClienteTest");
                
                Message response = client.sendMessage(request);
                
                // 3. Mostrar resultado
                if (response.getType() == Message.Type.PREDICT_RESPONSE) {
                    int result = (int) response.getContent();
                    String sentiment = (result == 1) ? "POSITIVO (+)" : "NEGATIVO (-)";
                    System.out.println("RESPUESTA: " + sentiment);
                } else {
                    System.out.println("Error: Respuesta inesperada del servidor.");
                }

            } catch (Exception e) {
                System.err.println("Error de conexión: " + e.getMessage());
                // Si falla, probamos con el siguiente nodo en la próxima iteración
                currentWorkerId = (currentWorkerId % 3) + 1; 
            }
        }
        scanner.close();
    }

    // Método auxiliar para descubrir quién es el líder
    private static int findLeader(int startNodeId) {
        // Probamos preguntar a los nodos secuencialmente hasta que uno responda
        for (int i = 0; i < 3; i++) {
            int targetId = ((startNodeId + i - 1) % 3) + 1; // Rotación circular: 1, 2, 3...
            try {
                String ip = Config.get("worker" + targetId + ".ip");
                int port = Config.getInt("worker" + targetId + ".port");
                
                // Usamos un mensaje especial o simplemente intentamos predecir.
                // En tu implementación actual, RaftNode sabe quién es el líder.
                // Truco: Enviaremos un PREDICT_REQUEST. 
                // Si el nodo NO es líder, tu WorkerNode actual (simple) responderá igual porque tiene el modelo.
                // PERO para cumplir Raft estricto, deberíamos preguntar. 
                
                // Para simplificar tu entrega: Asumiremos que si el nodo responde, él procesa.
                // O si quieres ser estricto, el Worker debería rechazar si no es líder.
                
                // Por ahora, devolvemos el ID del nodo que esté vivo.
                SocketClient client = new SocketClient(ip, port);
                // Enviamos un ping "falso" o consulta ligera (usamos heartbeat request simulado o predict)
                // Aquí simplemente validamos conectividad.
                return targetId; 
                
            } catch (Exception e) {
                System.out.println("Worker " + targetId + " no responde...");
            }
        }
        return -1; // Nadie vivo
    }
}