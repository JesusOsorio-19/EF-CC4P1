package network;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class SocketClient {
    private String host;
    private int port;

    public SocketClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    // Método síncrono: Envía pregunta y espera respuesta
    public Message sendMessage(Message request) throws IOException, ClassNotFoundException {
        try (Socket socket = new Socket(host, port);
             ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
             ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {

            // 1. Enviar
            out.writeObject(request);
            out.flush();

            // 2. Esperar respuesta (Bloqueante)
            return (Message) in.readObject();
        }
    }
}