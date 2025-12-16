package worker;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import utils.Config;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

public class WebMonitor {
    private HttpServer server;
    private WorkerNode worker;
    private int port;

    public WebMonitor(WorkerNode worker, int nodeId) {
        this.worker = worker;
        // El puerto web será el puerto del socket + 1000 (ej: 5001 -> 6001)
        this.port = Config.getInt("worker" + nodeId + ".port") + 1000; 
        
        try {
            // Crear servidor HTTP nativo (sin Tomcat/Jetty)
            server = HttpServer.create(new InetSocketAddress(port), 0);
            server.createContext("/", new DashboardHandler());
            server.setExecutor(null); // Default executor
            System.out.println("MONITOR WEB iniciado en: http://localhost:" + port);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void start() {
        if (server != null) server.start();
    }

    // Clase interna para manejar las peticiones HTTP
    class DashboardHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange t) throws IOException {
            String response = generateHtml();
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            
            t.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            t.sendResponseHeaders(200, bytes.length);
            
            OutputStream os = t.getResponseBody();
            os.write(bytes);
            os.close();
        }
    }

    private String generateHtml() {
        // Datos dinámicos del Worker
        String nodeId = String.valueOf(worker.getNodeId());
        String state = worker.getRaftState(); // Necesitamos agregar este getter en WorkerNode
        String term = String.valueOf(worker.getCurrentTerm()); // Necesitamos este getter
        String leader = String.valueOf(worker.getLeaderId()); // Necesitamos este getter
        String logSize = "0"; // Placeholder para logs de Raft
        
        // Estilo CSS simple embebido
        String css = "body { font-family: sans-serif; background: #f0f2f5; padding: 20px; }" +
                     ".card { background: white; padding: 20px; border-radius: 8px; box-shadow: 0 2px 4px rgba(0,0,0,0.1); max-width: 600px; margin: 0 auto; }" +
                     ".status { padding: 5px 10px; border-radius: 4px; font-weight: bold; }" +
                     ".LEADER { background: #d4edda; color: #155724; }" +
                     ".FOLLOWER { background: #cce5ff; color: #004085; }" +
                     ".CANDIDATE { background: #fff3cd; color: #856404; }" +
                     "h1 { border-bottom: 2px solid #eee; padding-bottom: 10px; }";

        return "<html><head><title>Worker " + nodeId + " Monitor</title>" +
               "<meta http-equiv='refresh' content='2'>" + // Auto-refresh cada 2 segundos
               "<style>" + css + "</style></head>" +
               "<body>" +
               "<div class='card'>" +
               "<h1>🤖 Worker Node " + nodeId + "</h1>" +
               "<p><strong>Estado Raft:</strong> <span class='status " + state + "'>" + state + "</span></p>" +
               "<p><strong>Termino Actual:</strong> " + term + "</p>" +
               "<p><strong>Líder Percibido:</strong> Nodo " + leader + "</p>" +
               "<hr>" +
               "<h3>📊 Estado del Sistema</h3>" +
               "<ul>" +
               "<li>Puerto Socket: " + (port - 1000) + "</li>" +
               "<li>Puerto Web: " + port + "</li>" +
               "<li>Modelo Cargado: Sí</li>" +
               "</ul>" +
               "</div>" +
               "</body></html>";
    }
}