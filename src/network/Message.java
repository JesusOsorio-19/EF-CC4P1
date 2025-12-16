package network;

import java.io.Serializable;

public class Message implements Serializable {
    private static final long serialVersionUID = 1L;

    // Tipos de mensajes posibles en el sistema
    public enum Type {
        // Fase 1: Entrenamiento
        TRAIN_DATA,         // Cliente envía lote de datos
        TRAIN_RESULT,       // Worker confirma entrenamiento
        
        // Fase 1.5: Sincronización de pesos (NUEVO)
        GET_WEIGHTS,        // Cliente pide pesos al worker
        WEIGHTS_RESPONSE,   // Worker envía sus pesos
        SET_WEIGHTS,        // Cliente envía pesos sincronizados
        WEIGHTS_UPDATE_SUCCESS, // Worker confirma actualización
        SAVE_MODEL,         // Cliente pide guardar modelo
        MODEL_SAVED,        // Worker confirma guardado
        
        // Fase 2: Consumo (Raft)
        RAFT_VOTE_REQUEST,  // Candidato pide votos
        RAFT_VOTE_RESPONSE, // Nodo vota
        RAFT_APPEND_ENTRIES,// Líder envía heartbeat/logs
        RAFT_HEARTBEAT,     // Solo para mantener vivo
        
        // Testeo
        PREDICT_REQUEST,    // Cliente pide clasificar
        PREDICT_RESPONSE,   // Líder devuelve resultado
        
        // Error
        ERROR               // Mensaje de error
    }

    private Type type;
    private Object content;
    private String senderId;

    public Message(Type type, Object content, String senderId) {
        this.type = type;
        this.content = content;
        this.senderId = senderId;
    }

    public Type getType() { return type; }
    public Object getContent() { return content; }
    public String getSenderId() { return senderId; }
    
    @Override
    public String toString() {
        return "Message{type=" + type + ", sender=" + senderId + "}";
    }
}