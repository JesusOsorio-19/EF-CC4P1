- Compilamos todo
```bash
javac src/network/*.java src/core/*.java src/utils/*.java src/worker/*.java src/client/*.java src/raft/*.java
```

- Luego en 3 terminales diferentes (se puede optimizar luego lo hago xd)
```bash
java -cp src worker.WorkerNode 1    # terminal 1
java -cp src worker.WorkerNode 2    # terminal 2
java -cp src worker.WorkerNode 3    # terminal 3
```

- Cuarto terminal

```bash
java -cp src client.TrainingClient
```

- Quinto terminal

```bash
java -cp src client.TestingClient
```

- Y mientras los WorkerNode están corriendp se puede visualizar en:
```
http://localhost:6001

http://localhost:6002

http://localhost:6003
```

Creo que no me olvido de nada más