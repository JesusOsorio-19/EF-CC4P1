package worker;

import core.DataProcessor;
import core.NeuralNetwork;
import core.TextClassifier;
import network.Message;
import network.SocketServer;
import utils.Config;
import raft.RaftNode;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WorkerNode {
    private int nodeId;
    private int port;
    private NeuralNetwork neuralNetwork;
    private TextClassifier classifier;
    private SocketServer server;
    private RaftNode raftNode;
    private WebMonitor webMonitor;

    public WorkerNode(int nodeId) {
        this.nodeId = nodeId;
        this.port = Config.getInt("worker" + nodeId + ".port");
        
        System.out.println("Inicializando Worker " + nodeId + " en puerto " + port + "...");
        
        this.raftNode = new RaftNode(nodeId); 
        this.raftNode.start();

        this.webMonitor = new WebMonitor(this, nodeId);
        this.webMonitor.start();

        initAI();
        startServer();
    }

    private void initAI() {
        try {
            String vocabPath = Config.get("dataset.vocabulary");
            Map<String, Integer> vocab = DataProcessor.loadVocabulary(vocabPath);

            int inputSize = vocab.size();
            int hiddenSize = Config.getInt("nn.hidden.size");
            int outputSize = Config.getInt("nn.output.size");
            double learningRate = Config.getDouble("nn.learning.rate");

            this.neuralNetwork = new NeuralNetwork(inputSize, hiddenSize, outputSize);
            this.neuralNetwork.setLearningRate(learningRate);
            
            this.classifier = new TextClassifier(this.neuralNetwork, vocab);
            
            System.out.println("IA Inicializada: Input=" + inputSize + ", Hidden=" + hiddenSize + ", LR=" + learningRate);

        } catch (IOException e) {
            System.err.println("Error cargando IA en Worker " + nodeId + ": " + e.getMessage());
        }
    }

    private void startServer() {
        this.server = new SocketServer(port) {
            @Override
            public Message processMessage(Message message) {
                if (message.getType() != Message.Type.RAFT_HEARTBEAT) {
                    System.out.println("Worker " + nodeId + " recibió mensaje: " + message.getType());
                }

                switch (message.getType()) {
                    case RAFT_VOTE_REQUEST:
                        String[] voteParts = ((String) message.getContent()).split(",");
                        int term = Integer.parseInt(voteParts[0]);
                        int candidateId = Integer.parseInt(voteParts[1]);
                        
                        boolean voteGranted = raftNode.handleVoteRequest(term, candidateId);
                        return new Message(Message.Type.RAFT_VOTE_RESPONSE, voteGranted ? "TRUE" : "FALSE", "Worker" + nodeId);

                    case RAFT_HEARTBEAT:
                        String[] hbParts = ((String) message.getContent()).split(",");
                        int hbTerm = Integer.parseInt(hbParts[0]);
                        int leaderId = Integer.parseInt(hbParts[1]);
                        
                        raftNode.handleHeartbeat(hbTerm, leaderId);
                        return new Message(Message.Type.RAFT_HEARTBEAT, "ACK", "Worker" + nodeId);

                    case TRAIN_DATA:
                        return handleTraining(message);

                    case PREDICT_REQUEST:
                        return handlePrediction(message);
                    
                    // CASOS PARA SINCRONIZACIÓN
                    case GET_WEIGHTS:
                        return handleGetWeights();
                    
                    case SET_WEIGHTS:
                        return handleSetWeights(message);
                    
                    case SAVE_MODEL:
                        return handleSaveModel(message);

                    default:
                        return new Message(Message.Type.ERROR, "Tipo desconocido", "Worker" + nodeId);
                }
            }
        };
        
        this.server.start();
    }

    private Message handleTraining(Message msg) {
        try {
            @SuppressWarnings("unchecked")
            List<DataProcessor.LabeledData> dataChunk = (List<DataProcessor.LabeledData>) msg.getContent();
            
            int epochs = Config.getInt("nn.epochs");
            System.out.println("Iniciando entrenamiento con " + dataChunk.size() + " registros por " + epochs + " épocas.");

            for (int i = 0; i < epochs; i++) {
                for (DataProcessor.LabeledData data : dataChunk) {
                    classifier.train(data.text, data.label);
                }
            }
            
            System.out.println("Entrenamiento finalizado en Worker " + nodeId);
            return new Message(Message.Type.TRAIN_RESULT, "OK: Modelo entrenado en Worker " + nodeId, "Worker" + nodeId);

        } catch (Exception e) {
            e.printStackTrace();
            return new Message(Message.Type.TRAIN_RESULT, "ERROR: " + e.getMessage(), "Worker" + nodeId);
        }
    }
    
    private Message handlePrediction(Message msg) {
        String text = (String) msg.getContent();
        int result = classifier.predict(text);
        return new Message(Message.Type.PREDICT_RESPONSE, result, "Worker" + nodeId);
    }
    
    // NUEVOS MÉTODOS PARA SINCRONIZACIÓN
    
    private Message handleGetWeights() {
        try {
            double[] weights = neuralNetwork.getWeights();
            System.out.println("Enviando " + weights.length + " pesos al cliente");
            return new Message(Message.Type.WEIGHTS_RESPONSE, weights, "Worker" + nodeId);
        } catch (Exception e) {
            System.err.println("Error obteniendo pesos: " + e.getMessage());
            return new Message(Message.Type.ERROR, "Error: " + e.getMessage(), "Worker" + nodeId);
        }
    }
    
    private Message handleSetWeights(Message msg) {
        try {
            double[] newWeights = (double[]) msg.getContent();
            neuralNetwork.setWeights(newWeights);
            System.out.println("Pesos sincronizados actualizados en Worker " + nodeId);
            return new Message(Message.Type.WEIGHTS_UPDATE_SUCCESS, "Pesos actualizados correctamente", "Worker" + nodeId);
        } catch (Exception e) {
            System.err.println("Error actualizando pesos: " + e.getMessage());
            return new Message(Message.Type.ERROR, "Error: " + e.getMessage(), "Worker" + nodeId);
        }
    }
    
    private Message handleSaveModel(Message msg) {
        try {
            String modelPath = (String) msg.getContent();
            neuralNetwork.saveModel(modelPath);
            return new Message(Message.Type.MODEL_SAVED, "Modelo guardado en: " + modelPath, "Worker" + nodeId);
        } catch (Exception e) {
            System.err.println("Error guardando modelo: " + e.getMessage());
            return new Message(Message.Type.ERROR, "Error guardando: " + e.getMessage(), "Worker" + nodeId);
        }
    }

    public int getNodeId() { return nodeId; }
    
    // Estos métodos delegan la consulta al RaftNode
    public String getRaftState() { 
        return raftNode.getState().toString(); 
    }
    
    public int getCurrentTerm() {
        return raftNode.getCurrentTerm();
    }
    
    public int getLeaderId() {
        return raftNode.getLeaderId();
    }

    public static void main(String[] args) {
        if (args.length < 1) {
            System.out.println("Uso: java worker.WorkerNode <nodeId>");
            System.exit(1);
        }
        int id = Integer.parseInt(args[0]);
        new WorkerNode(id);
    }
}