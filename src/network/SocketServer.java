package network;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;

public abstract class SocketServer implements Runnable {
    private int port;
    private boolean running;
    private ServerSocket serverSocket;

    public SocketServer(int port) {
        this.port = port;
    }

    public void start() {
        running = true;
        new Thread(this).start();
        System.out.println("Servidor escuchando en puerto " + port);
    }

    public void stop() {
        running = false;
        try {
            if (serverSocket != null) serverSocket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void run() {
        try {
            serverSocket = new ServerSocket(port);
            while (running) {
                // Aceptamos conexión (bloqueante)
                Socket clientSocket = serverSocket.accept();
                
                // Procesamos cada cliente en un hilo separado
                new Thread(() -> handleConnection(clientSocket)).start();
            }
        } catch (IOException e) {
            if (running) e.printStackTrace();
        }
    }

    private void handleConnection(Socket socket) {
        try (
            ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream())
        ) {
            // Leemos el mensaje enviado
            Message message = (Message) in.readObject();
            
            // Lógica abstracta: cada Worker definirá qué hacer con el mensaje
            Message response = processMessage(message);
            
            // Respondemos
            if (response != null) {
                out.writeObject(response);
                out.flush();
            }
            
        } catch (Exception e) {
            System.err.println("Error procesando conexión: " + e.getMessage());
        } finally {
            try { socket.close(); } catch (IOException e) {}
        }
    }

    // Este método lo implementará tu WorkerNode para decidir qué hacer
    public abstract Message processMessage(Message message);
}