# Kafka Docker Configuration

## 1. Overview

Apache Kafka can run inside Docker containers, allowing applications to communicate through a distributed event-streaming platform without installing Kafka directly on the host.

A typical local development setup consists of:

- **Kafka broker:** Stores records in topics and handles producer/consumer requests.
- **Kafka controller:** Manages cluster metadata, broker membership, and partition leadership.
- **Kafka UI:** Optional web interface for inspecting and managing Kafka.
- **Docker volume:** Persists Kafka data across container restarts and recreation.

Modern Kafka deployments use **KRaft** (Kafka Raft), which eliminates the ZooKeeper dependency. Kafka 4.0 removed ZooKeeper support entirely.

## 2. Kafka Architecture: KRaft

KRaft introduces an internal metadata management and consensus mechanism based on Raft.

Kafka nodes can have two roles:

- `broker`: Handles client requests, stores topic partitions, and serves producers and consumers.
- `controller`: Manages cluster metadata and coordinates cluster operations.

For local development, both roles can run in the same process:

```yaml
KAFKA_PROCESS_ROLES: broker,controller
```

This is called a combined broker/controller configuration.

Production deployments generally separate these roles to isolate metadata management from data-serving workloads.

## 3. Kafka Docker Configuration

Example using the official Apache Kafka image:

```yaml
services:
  kafka:
    image: apache/kafka:3.8.0
    container_name: kafka
    ports:
      - "9092:9092"
    environment:
      # KRaft node configuration
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller

      # Network listeners
      KAFKA_LISTENERS: PLAINTEXT://:29092,CONTROLLER://:9093,PLAINTEXT_HOST://:9092
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:29092,PLAINTEXT_HOST://localhost:9092

      # Controller configuration
      KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
      KAFKA_CONTROLLER_QUORUM_VOTERS: 1@localhost:9093

      # Security and inter-broker communication
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT
      KAFKA_INTER_BROKER_LISTENER_NAME: PLAINTEXT

      # Replication (single broker)
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: 1
      KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 1

      # Cluster identity
      CLUSTER_ID: "4L6g3nShT-eMCtK--X86sw"

      # Storage
      KAFKA_LOG_DIRS: /var/lib/kafka/data

    volumes:
      - kafka_data:/var/lib/kafka/data

volumes:
  kafka_data:
```

### 3.1 Node Identification and Roles

**`KAFKA_NODE_ID`**

Uniquely identifies a Kafka node within the cluster. Each node must have a unique ID.

**`KAFKA_PROCESS_ROLES`**

Determines the responsibilities of the Kafka process:

- `broker`: Stores messages and handles client requests.
- `controller`: Manages cluster metadata and coordination.

A node can have both roles (`broker,controller`) or just one.

### 3.2 Listeners and Advertised Listeners

These are among the most important Kafka configuration properties.

**`KAFKA_LISTENERS`**

Defines the network interfaces and ports on which Kafka accepts connections.

Example:

```yaml
KAFKA_LISTENERS: PLAINTEXT://:29092,CONTROLLER://:9093,PLAINTEXT_HOST://:9092
```

| Listener         |  Port | Purpose                          |
| ---------------- | ----: | -------------------------------- |
| `PLAINTEXT`      | 29092 | Internal Docker clients          |
| `CONTROLLER`     |  9093 | KRaft controller communication   |
| `PLAINTEXT_HOST` |  9092 | Applications running on the host |

**`KAFKA_ADVERTISED_LISTENERS`**

Defines the addresses Kafka communicates to clients through metadata responses.

Why is this necessary?

Consider two clients:

- A Spring Boot application running inside Docker.
- A Kafka client running directly on the host.

They cannot necessarily use the same hostname.

| Client             | Address          |
| ------------------ | ---------------- |
| Docker application | `kafka:29092`    |
| Kafka UI           | `kafka:29092`    |
| Host application   | `localhost:9092` |

Kafka clients initially connect through a bootstrap address. Kafka then returns metadata containing the broker addresses that clients should use for subsequent communication.

If Kafka advertises `localhost:9092` to a Docker application, that application attempts to connect to itself rather than the Kafka container.

Therefore, separate listeners and advertised addresses are needed.

**Important distinction:**

- `listeners`: Where Kafka binds and accepts connections.
- `advertised.listeners`: Which addresses Kafka tells clients to use.

### 3.3 Controller Configuration

**`KAFKA_CONTROLLER_LISTENER_NAMES`**

Identifies the listener reserved for controller communication.

```yaml
KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
```

This corresponds to the `CONTROLLER` listener defined in `KAFKA_LISTENERS`.

**`KAFKA_CONTROLLER_QUORUM_VOTERS`**

Defines the controller nodes participating in the KRaft metadata quorum.

Format:

```text
node_id@hostname:port
```

Example:

```yaml
KAFKA_CONTROLLER_QUORUM_VOTERS: 1@localhost:9093
```

For a single-node deployment, there is only one controller voter.

A multi-controller deployment might use:

```yaml
KAFKA_CONTROLLER_QUORUM_VOTERS: 1@controller-1:9093,2@controller-2:9093,3@controller-3:9093
```

The controllers maintain a replicated metadata log and use Raft consensus to elect an active controller.

### 3.4 Security Protocol Mapping

**`KAFKA_LISTENER_SECURITY_PROTOCOL_MAP`**

Maps listener names to security protocols.

```yaml
KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT
```

Supported protocols include:

| Protocol         | Description                        |
| ---------------- | ---------------------------------- |
| `PLAINTEXT`      | No encryption or authentication    |
| `SSL`            | TLS encryption                     |
| `SASL_PLAINTEXT` | Authentication without encryption  |
| `SASL_SSL`       | Authentication with TLS encryption |

For local development, PLAINTEXT is generally sufficient. Production deployments should configure appropriate authentication and encryption.

### 3.5 Inter-Broker Communication

**`KAFKA_INTER_BROKER_LISTENER_NAME`**

Defines which listener brokers use to communicate with one another.

```yaml
KAFKA_INTER_BROKER_LISTENER_NAME: PLAINTEXT
```

Broker-to-broker communication is needed for operations such as partition replication and coordination.

Although this setting is required in the example, a single-broker deployment has no other brokers to communicate with.

### 3.6 Replication Settings

Kafka maintains internal topics for its own operations.

**`KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR`**

Controls the replication factor of `__consumer_offsets`, which stores consumer group offsets.

**`KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR`**

Controls the replication factor of `__transaction_state`, which stores transactional metadata.

**`KAFKA_TRANSACTION_STATE_LOG_MIN_ISR`**

Defines the minimum number of in-sync replicas required for transactional state log writes.

ISR means In-Sync Replicas: replicas sufficiently synchronized with the partition leader.

For a single-broker deployment, these values are set to `1`, because no additional brokers are available for replication.

For production, higher replication factors (commonly 3) are preferable, assuming sufficient brokers are available.

### 3.7 Cluster ID

**`CLUSTER_ID`**

Uniquely identifies the Kafka cluster.

In KRaft mode, Kafka uses this ID when formatting its storage directories.

Generate one using:

```bash
bin/kafka-storage.sh random-uuid
```

Keep the cluster ID stable across container restarts and use the same ID for all nodes belonging to the cluster.

### 3.8 Persistent Storage

Kafka stores messages and metadata on disk.

The `KAFKA_LOG_DIRS` property defines where Kafka stores its log data:

```yaml
KAFKA_LOG_DIRS: /var/lib/kafka/data
```

A named Docker volume makes this data persistent:

```yaml
volumes:
  - kafka_data:/var/lib/kafka/data
```

And at the root of Compose:

```yaml
volumes:
  kafka_data:
```

Without a persistent volume, deleting and recreating the container can result in losing its stored data.

| Docker operation         | Data preserved? |
| ------------------------ | --------------- |
| `docker compose restart` | Yes             |
| `docker compose stop`    | Yes             |
| `docker compose down`    | Yes             |
| `docker compose down -v` | No              |

In KRaft combined-node deployments, the persistent storage also contains the cluster metadata log.

## 4. Kafka UI

Kafka UI is an optional third-party application that provides a graphical interface for inspecting Kafka.

Example:

```yaml
kafka-ui:
  image: provectuslabs/kafka-ui:latest
  container_name: kafka-ui
  ports:
    - "8081:8080"
  environment:
    KAFKA_CLUSTERS_0_NAME: local
    KAFKA_CLUSTERS_0_BOOTSTRAPSERVERS: kafka:29092
  depends_on:
    - kafka
```

Important properties:

- `KAFKA_CLUSTERS_0_NAME`: Display name of the cluster.
- `KAFKA_CLUSTERS_0_BOOTSTRAPSERVERS`: Kafka bootstrap address.
- `depends_on`: Starts Kafka before Kafka UI, but does not guarantee Kafka is ready to accept connections.

Kafka UI can inspect topics, partitions, consumer groups, messages, brokers, and other cluster information.

Access it through:

```text
http://localhost:8081
```

Kafka UI communicates with Kafka through the Docker network, which is why it uses `kafka:29092` instead of `localhost:9092`.

## 5. Connection Reference

For the example configuration:

| Component           | Address                |
| ------------------- | ---------------------- |
| Host applications   | `localhost:9092`       |
| Docker applications | `kafka:29092`          |
| Kafka UI            | `localhost:8081`       |
| Controller listener | Port `9093` (internal) |
| Persistent storage  | `kafka_data`           |

Remember that bootstrap servers are not necessarily the only servers clients connect to. Kafka returns broker metadata after the initial connection, so advertised addresses must be reachable by the client.

---

## 6. Legacy Configuration: ZooKeeper Mode

Before KRaft, Kafka relied on Apache ZooKeeper for cluster coordination and metadata management.

ZooKeeper was responsible for maintaining coordination information and facilitating controller election. The active Kafka controller was still a Kafka broker.

Kafka introduced KRaft in version 2.8 (2021), declared it production-ready in 3.3 (2022), deprecated ZooKeeper mode in 3.5 (2023), and removed ZooKeeper support in 4.0 (2025).

The following example illustrates a legacy Kafka deployment using ZooKeeper.

### Docker Compose

```yaml
services:
  zookeeper:
    image: confluentinc/cp-zookeeper:7.5.0
    container_name: zookeeper
    ports:
      - "2181:2181"
    environment:
      ZOOKEEPER_CLIENT_PORT: 2181
      ZOOKEEPER_TICK_TIME: 2000
    volumes:
      - zookeeper_data:/var/lib/zookeeper/data
      - zookeeper_logs:/var/lib/zookeeper/log

  kafka:
    image: confluentinc/cp-kafka:7.5.0
    container_name: kafka
    depends_on:
      - zookeeper
    ports:
      - "9092:9092"
    environment:
      KAFKA_BROKER_ID: 1

      # ZooKeeper connection
      KAFKA_ZOOKEEPER_CONNECT: zookeeper:2181

      # Listeners
      KAFKA_LISTENERS: PLAINTEXT://0.0.0.0:29092,PLAINTEXT_HOST://0.0.0.0:9092
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:29092,PLAINTEXT_HOST://localhost:9092
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT
      KAFKA_INTER_BROKER_LISTENER_NAME: PLAINTEXT

      # Single-broker replication
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
    volumes:
      - kafka_data:/var/lib/kafka/data

volumes:
  zookeeper_data:
  zookeeper_logs:
  kafka_data:
```

### Important Differences

| KRaft configuration               | Legacy ZooKeeper configuration |
| --------------------------------- | ------------------------------ |
| `KAFKA_NODE_ID`                   | `KAFKA_BROKER_ID`              |
| `KAFKA_PROCESS_ROLES`             | Not used                       |
| `KAFKA_CONTROLLER_LISTENER_NAMES` | Not used                       |
| `KAFKA_CONTROLLER_QUORUM_VOTERS`  | Not used                       |
| `CLUSTER_ID`                      | Not configured in this example |
| `KAFKA_ZOOKEEPER_CONNECT`         | Not used                       |

In ZooKeeper mode:

1. ZooKeeper starts and exposes its client port.
2. Kafka connects to ZooKeeper using `KAFKA_ZOOKEEPER_CONNECT`.
3. Kafka registers itself with ZooKeeper.
4. A Kafka broker becomes the active controller.
5. The controller coordinates cluster operations using ZooKeeper.

**Note:** This is a legacy example using Confluent Platform images. It is not compatible with Kafka 4.0. For new deployments, use KRaft.
