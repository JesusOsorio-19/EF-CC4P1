package raft;

import network.Message;
import network.SocketClient;
import utils.Config;

import java.util.Random;

public class RaftNode implements Runnable {
    
    private int nodeId;
    private RaftState state;
    private int currentTerm; // Mandato actual (época de votación)
    private int votedFor;    // A quién voté en este mandato (-1 si nadie)
    private int leaderId;    // Quién creo que es el líder actual
    
    private long lastHeartbeatTime; // Última vez que supe del líder
    private boolean running;
    
    // Configuración de tiempos (leída de properties)
    private int electionTimeout;
    
    public RaftNode(int nodeId) {
        this.nodeId = nodeId;
        this.state = RaftState.FOLLOWER; // Todos empiezan como seguidores
        this.currentTerm = 0;
        this.votedFor = -1;
        this.leaderId = -1;
        this.lastHeartbeatTime = System.currentTimeMillis();
        
        // Timeout aleatorio para evitar empates (entre 300ms y 600ms según tu config)
        resetElectionTimeout();
    }
    
    public void start() {
        this.running = true;
        new Thread(this).start(); // Corre en su propio hilo
        System.out.println("LOG: Módulo Raft iniciado en Worker " + nodeId);
    }

    private void resetElectionTimeout() {
        int min = Config.getInt("raft.election.timeout.min");
        int max = Config.getInt("raft.election.timeout.max");
        this.electionTimeout = min + new Random().nextInt(max - min);
    }

    @Override
    public void run() {
        while (running) {
            try {
                switch (state) {
                    case FOLLOWER:
                        runFollower();
                        break;
                    case CANDIDATE:
                        runCandidate();
                        break;
                    case LEADER:
                        runLeader();
                        break;
                }
                Thread.sleep(50); // Pequeña pausa para no quemar CPU
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }
    }

    // --- LÓGICA DE ESTADOS ---

    private void runFollower() {
        // Si pasa mucho tiempo sin saber del líder -> Me convierto en Candidato
        if (System.currentTimeMillis() - lastHeartbeatTime > electionTimeout) {
            System.out.println("ALERTA: Timeout de elección. Worker " + nodeId + " se postula a LÍDER.");
            state = RaftState.CANDIDATE;
        }
    }

    private void runCandidate() {
        // 1. Iniciar nueva elección
        currentTerm++;
        votedFor = nodeId; // Me voto a mí mismo
        int votesReceived = 1;
        resetElectionTimeout();
        long electionStartTime = System.currentTimeMillis();

        System.out.println("Worker " + nodeId + " iniciando elección para Term " + currentTerm);

        // 2. Pedir votos a los demás (Simplificado: enviamos mensaje a todos)
        // NOTA: En un sistema real esto es asíncrono. Aquí simularemos la lógica.
        for (int i = 1; i <= 3; i++) {
            if (i == nodeId) continue; // No me pido voto a mí mismo
            
            if (requestVoteFrom(i)) {
                votesReceived++;
            }
        }

        // 3. Conteo de votos
        if (votesReceived >= 2) { // Mayoría simple de 3 es 2
            System.out.println("Worker " + nodeId + " es el nuevo LÍDER (Votos: " + votesReceived + ")");
            state = RaftState.LEADER;
            leaderId = nodeId;
            sendHeartbeats(); // Asumir mando inmediatamente
        } else {
            // Si no gané y pasó el tiempo, vuelvo a ser Follower y espero
            if (System.currentTimeMillis() - electionStartTime > electionTimeout) {
                state = RaftState.FOLLOWER; 
            }
        }
    }

    private void runLeader() {
        // El líder solo envía latidos periódicamente para decir "Sigo vivo"
        if (System.currentTimeMillis() - lastHeartbeatTime > Config.getInt("raft.heartbeat.interval")) {
            sendHeartbeats();
            lastHeartbeatTime = System.currentTimeMillis();
        }
    }

    // --- COMUNICACIÓN ---

    private boolean requestVoteFrom(int targetNodeId) {
        // Aquí usaremos SocketClient para enviar un mensaje RAFT_VOTE_REQUEST
        try {
            String ip = Config.get("worker" + targetNodeId + ".ip");
            int port = Config.getInt("worker" + targetNodeId + ".port");
            SocketClient client = new SocketClient(ip, port);
            
            // Enviamos: Tipo, (Term, CandidateId), Sender
            String content = currentTerm + "," + nodeId; 
            Message msg = new Message(Message.Type.RAFT_VOTE_REQUEST, content, "Worker" + nodeId);
            
            Message response = client.sendMessage(msg);
            
            // Si responde TRUE, nos dio el voto
            return response.getContent().toString().equals("TRUE");
            
        } catch (Exception e) {
            // Si falla la conexión, asumimos que no votó
            return false;
        }
    }

    private void sendHeartbeats() {
        for (int i = 1; i <= 3; i++) {
            if (i == nodeId) continue;
            try {
                String ip = Config.get("worker" + i + ".ip");
                int port = Config.getInt("worker" + i + ".port");
                SocketClient client = new SocketClient(ip, port);
                
                String content = currentTerm + "," + nodeId; // Term, LeaderId
                Message msg = new Message(Message.Type.RAFT_HEARTBEAT, content, "Worker" + nodeId);
                client.sendMessage(msg); // No esperamos respuesta compleja
                
            } catch (Exception e) {
                // Ignorar errores de heartbeat (el nodo puede estar caído)
            }
        }
    }
    
    // --- MÉTODOS PARA PROCESAR MENSAJES ENTRANTES (Desde WorkerNode) ---
    
    public synchronized boolean handleVoteRequest(int term, int candidateId) {
        // Regla básica: Si el término es mayor o igual y no he votado...
        if (term > currentTerm) {
            currentTerm = term;
            votedFor = -1;
            state = RaftState.FOLLOWER; // Si era líder o candidato, me bajo
        }
        
        if (term == currentTerm && (votedFor == -1 || votedFor == candidateId)) {
            votedFor = candidateId;
            lastHeartbeatTime = System.currentTimeMillis(); // Reset timeout
            System.out.println("Voto OTORGADO a Worker " + candidateId + " para Term " + term);
            return true;
        }
        return false;
    }
    
    public synchronized void handleHeartbeat(int term, int leaderId) {
        if (term >= currentTerm) {
            currentTerm = term;
            this.leaderId = leaderId;
            state = RaftState.FOLLOWER;
            lastHeartbeatTime = System.currentTimeMillis(); // Sigo vivo gracias al líder
            // System.out.println("Heartbeat recibido de Líder " + leaderId); // Comentado para no llenar log
        }
    }
    
    public boolean isLeader() {
        return state == RaftState.LEADER;
    }
    
    public RaftState getState() { 
        return state; 
    }
    public int getCurrentTerm() { 
        return currentTerm; 
    }

    public int getLeaderId() {
        return leaderId;
    }
}