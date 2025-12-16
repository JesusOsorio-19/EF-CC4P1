package raft;

public enum RaftState {
    FOLLOWER,   // Escucha al líder, espera órdenes
    CANDIDATE,  // Se postuló para líder, está pidiendo votos
    LEADER      // Es el jefe, maneja al cliente y mantiene a raya a los followers
}