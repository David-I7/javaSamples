# Apache Kafka --- Concepts & Architecture

## Table of Contents

1.  [Introduction](#1-introduction)
2.  [Kafka Architecture](#2-kafka-architecture)
3.  [Topics, Partitions, and Offsets](#3-topics-partitions-and-offsets)
4.  [Message Structure](#4-message-structure)
5.  [Message Lifecycle](#5-message-lifecycle)
6.  [Producers and Publishing](#6-producers-and-publishing)
7.  [Consumers and Consumer Groups](#7-consumers-and-consumer-groups)
8.  [Delivery Semantics and
    Reliability](#8-delivery-semantics-and-reliability)
9.  [Replication and Fault
    Tolerance](#9-replication-and-fault-tolerance)
10. [Ordering and Message
    Processing](#10-ordering-and-message-processing)
11. [Retention, Compaction, and
    Replay](#11-retention-compaction-and-replay)
12. [Kafka Transactions and Exactly-Once
    Processing](#12-kafka-transactions-and-exactly-once-processing)
13. [Kafka Cluster Architecture and
    Metadata](#13-kafka-cluster-architecture-and-metadata)
14. [Performance and Scalability](#14-performance-and-scalability)
15. [Kafka Connect and Kafka
    Streams](#15-kafka-connect-and-kafka-streams)
16. [Monitoring and Operational
    Concerns](#16-monitoring-and-operational-concerns)
17. [Kafka vs RabbitMQ](#17-kafka-vs-rabbitmq)
18. [Common Use Cases](#18-common-use-cases)
19. [Key Concepts Summary](#19-key-concepts-summary)

------------------------------------------------------------------------

# 1. Introduction

## What Is Apache Kafka?

Apache Kafka is a distributed event streaming platform. It is designed
to publish, store, process, and consume streams of records across
distributed applications.

Kafka is commonly used as the central event backbone of a system.
Applications publish events to Kafka, and independent applications
consume those events at their own pace.

Examples of events include:

-   `OrderCreated`
-   `PaymentCompleted`
-   `UserRegistered`
-   `InventoryUpdated`
-   `PageViewed`

Kafka differs from a traditional queue-oriented message broker in an
important way: records are generally retained in Kafka for a configured
period or according to a compaction policy, even after consumers read
them.

Consumers track their own positions in a log. This allows multiple
consumer applications to read the same event stream independently and
allows events to be replayed.

## Why Use Kafka?

Consider an application composed of several services:

-   Order Service
-   Payment Service
-   Inventory Service
-   Notification Service
-   Analytics Service

When an order is created, several parts of the system may need to react.

Without an event streaming platform, the Order Service might need to
call each service directly. This creates dependencies between services
and makes it harder to add new consumers.

With Kafka, the Order Service publishes an `OrderCreated` event to a
topic. Other services subscribe to that topic independently.

``` text
                    +----------------+
                    |  Order Service |
                    +----------------+
                            |
                            | OrderCreated
                            v
                    +----------------+
                    | Kafka: orders  |
                    +----------------+
                      /      |       \
                     /       |        \
                    v        v         v
             +----------+ +----------+ +-----------+
             | Inventory| |Notification| | Analytics |
             | Service  | | Service    | | Service   |
             +----------+ +------------+ +-----------+
```

### Main Benefits

-   **Decoupling:** Producers do not need to know which applications
    consume their events.
-   **Durable event storage:** Records can remain available after they
    have been consumed.
-   **Replayability:** Consumers can reread retained records by
    resetting their offsets.
-   **Scalability:** Topics can be partitioned and processed in
    parallel.
-   **Fault tolerance:** Partitions can be replicated across brokers.
-   **Multiple independent consumers:** Different applications can read
    the same topic without competing with one another, provided they use
    different consumer groups.
-   **Stream processing:** Events can be transformed, joined,
    aggregated, and routed as continuous data streams.

## Kafka Is Not Just a Message Queue

A traditional work queue generally removes a message after it has been
acknowledged. Kafka instead stores records in a partition log and tracks
consumer progress separately.

This difference enables:

-   Independent consumers to read the same records.
-   Consumers to replay previously read records.
-   Multiple applications to process the same event history for
    different purposes.
-   Data integration and continuous stream processing.

Kafka can also implement work distribution through consumer groups,
where members divide a topic's partitions among themselves.

------------------------------------------------------------------------

# 2. Kafka Architecture

Kafka is a distributed system made up of brokers, topics, partitions,
producers, and consumers.

## 2.1 Broker

A broker is a Kafka server that stores data and serves client requests.

A Kafka cluster consists of one or more brokers.

Each broker:

-   Stores some topic partitions.
-   Accepts records from producers.
-   Serves records to consumers.
-   Replicates partition data when it is a replica or leader for a
    partition.
-   Participates in cluster coordination and metadata management.

A topic can have partitions distributed across multiple brokers.

``` text
                 Kafka Cluster
        +--------------------------------+
        |                                |
        |  +----------+  +----------+    |
        |  | Broker 1 |  | Broker 2 |    |
        |  +----------+  +----------+    |
        |       |             |          |
        |  Partition 0   Partition 1     |
        |  Partition 2   Partition 3     |
        |                                |
        +--------------------------------+
```

A broker is not necessarily responsible for every partition. Partition
placement distributes storage and work across the cluster.

## 2.2 Topic

A topic is a named logical stream of records.

Examples:

``` text
orders
payments
user-events
inventory-updates
```

Producers publish records to topics, and consumers subscribe to topics.

A topic is divided into partitions. Partitions are the unit of
parallelism and replication in Kafka.

## 2.3 Partition

A partition is an ordered, append-only log of records.

Each record in a partition receives an offset, which identifies its
position within that partition.

``` text
Topic: orders
Partition 0:

Offset 0 -> OrderCreated(orderId=101)
Offset 1 -> OrderCreated(orderId=102)
Offset 2 -> OrderCreated(orderId=103)
Offset 3 -> OrderCreated(orderId=104)
```

New records are appended to the end of the partition log.

Kafka guarantees ordering within a partition, not across all partitions
of a topic.

A topic with multiple partitions can distribute records across brokers
and allow multiple consumers to process different partitions
concurrently.

## 2.4 Producer

A producer is an application that publishes records to Kafka topics.

For example, the Order Service publishes an `OrderCreated` record to the
`orders` topic.

The producer can specify a key, value, headers, and other record
metadata.

The key is often used to determine the partition to which a record is
sent.

## 2.5 Consumer

A consumer is an application that reads records from Kafka topics.

Consumers maintain their position in each partition using offsets.

Unlike a typical queue consumer, reading a record does not delete it
from Kafka. The record remains available according to the topic's
retention policy.

## 2.6 Consumer Group

A consumer group is a set of consumers that cooperate to consume a
topic.

Within a consumer group, each partition is assigned to at most one
consumer at a time.

Different consumer groups can independently read the same topic.

For example:

``` text
Topic: orders (3 partitions)

                    Kafka Topic
                  +---+---+---+
                  | P0| P1| P2|
                  +---+---+---+
                    |   |   |
        +-----------+   |   +-----------+
        |               |               |
        v               v               v
  Consumer Group A: Inventory Service
        C1              C2              C3

  Consumer Group B: Analytics Service
        C1              C1              C1
```

The diagram illustrates the logical idea: each group maintains its own
consumption progress. The actual number and assignment of consumers
depend on the group configuration.

A consumer group is useful for scaling one application horizontally.
Separate groups are useful when multiple applications need independent
copies of the event stream.

## 2.7 Controller and Cluster Metadata

Kafka clusters need to coordinate broker membership, partition
leadership, and metadata.

In modern Kafka deployments, KRaft mode uses a controller quorum to
manage cluster metadata. Older deployments used ZooKeeper for this
coordination.

The controller is responsible for operations such as:

-   Tracking broker membership.
-   Managing partition leadership.
-   Coordinating metadata changes.
-   Responding to broker failures.

The controller is a cluster role, not the same thing as a partition
leader.

------------------------------------------------------------------------

# 3. Topics, Partitions, and Offsets

These three concepts are central to understanding Kafka.

## 3.1 Topics

A topic groups related records into a named stream.

For example:

``` text
orders
payments
users
shipments
```

A producer publishes to a topic, and a consumer subscribes to one or
more topics.

Topics are logical resources. Their records are physically stored in
partitions distributed across brokers.

## 3.2 Partitions

A topic is split into one or more partitions.

Example:

``` text
Topic: orders

Partition 0: [record] [record] [record] [record]
Partition 1: [record] [record] [record]
Partition 2: [record] [record] [record] [record]
```

Partitions provide:

1.  **Parallelism:** Different consumers can process different
    partitions concurrently.
2.  **Distribution:** Partitions can be placed on different brokers.
3.  **Scalability:** A topic's data and processing workload can be
    spread across a cluster.
4.  **Ordering:** Records within one partition have a defined order.

The number of partitions is therefore an important design decision.

More partitions can increase potential parallelism, but they also
introduce overhead and can affect metadata, file handles, recovery, and
consumer coordination.

## 3.3 Offsets

An offset is a record's position within a partition.

Offsets are partition-specific, not globally unique across a topic.

For example:

``` text
Topic: orders

Partition 0:
  Offset 0 -> Order 101
  Offset 1 -> Order 102
  Offset 2 -> Order 103

Partition 1:
  Offset 0 -> Order 201
  Offset 1 -> Order 202
```

Offset `1` in Partition 0 is different from offset `1` in Partition 1.

Consumers use offsets to track how far they have progressed through each
partition.

## 3.4 Log End Offset and Consumer Position

A partition has a log end position representing the point at which new
records would be appended.

A consumer tracks a position from which it will fetch records. It also
commits offsets to record its progress.

A committed offset is generally the position of the next record the
consumer should read, rather than the offset of the last record it
successfully processed.

For example, if offsets 0 through 9 have been processed, the committed
offset is normally 10.

The distinction between the consumer's current position and its
committed position matters when a consumer restarts or fails.

------------------------------------------------------------------------

# 4. Message Structure

Kafka stores records. A record consists of several fields.

## 4.1 Record Components

A Kafka record can contain:

  -----------------------------------------------------------------------
  Field                               Purpose
  ----------------------------------- -----------------------------------
  Key                                 Identifies or groups related
                                      records; often used for partition
                                      selection

  Value                               The actual payload

  Headers                             Optional key-value metadata

  Timestamp                           Record timestamp

  Offset                              Position within the partition;
                                      assigned by Kafka

  Partition                           Partition in which the record is
                                      stored
  -----------------------------------------------------------------------

Example event:

``` json
{
  "eventType": "OrderCreated",
  "orderId": 101,
  "customerId": 50,
  "totalAmount": 2499.00,
  "currency": "EUR",
  "items": [
    {
      "productId": 501,
      "quantity": 2
    }
  ]
}
```

The record could be published with:

``` text
Topic: orders
Key: order-101
Value: JSON payload
Headers:
  event-version: 1
  source: order-service
```

The key and value are byte arrays at the protocol level. Applications
commonly serialize them as strings, JSON, Avro, Protobuf, or other
formats.

## 4.2 Why Record Keys Matter

A producer can provide a key when publishing a record.

When a key is present, the default partitioning behavior generally
hashes the key to select a partition.

For example:

``` text
Key: order-101  -> Partition 2
Key: order-102  -> Partition 0
Key: order-103  -> Partition 1
```

Records with the same key are normally routed to the same partition,
provided the partitioning configuration and partition count remain
compatible.

This is useful when events for the same entity must be consumed in
partition order.

For example, all events for `order-101` can be routed to the same
partition:

``` text
OrderCreated(order-101)
OrderPaid(order-101)
OrderShipped(order-101)
```

This does not guarantee that application processing is correct or that
records across different partitions are ordered.

## 4.3 Serialization

Kafka does not interpret the contents of a record's key or value.

The producer serializes application objects into bytes, and the consumer
deserializes those bytes.

Common formats include:

-   JSON.
-   Avro.
-   Protocol Buffers.
-   String or primitive encodings.

A schema-based format can help maintain compatibility as event
structures evolve.

A schema registry is commonly used with formats such as Avro and
Protobuf, although it is an additional component rather than a
requirement of Kafka itself.

------------------------------------------------------------------------

# 5. Message Lifecycle

A typical Kafka message lifecycle looks like this:

1.  An application creates a record.
2.  The producer serializes the key and value.
3.  The producer's partitioner selects a partition.
4.  The producer sends the record to the partition's leader broker.
5.  The leader appends the record to its partition log.
6.  The record is replicated to follower replicas according to the
    replication configuration.
7.  The broker responds according to the producer's acknowledgement
    setting.
8.  A consumer fetches the record from the partition.
9.  The consumer processes the record.
10. The consumer commits its offset to record its progress.

``` text
+------------------+
| Producer         |
| Creates record   |
+------------------+
         |
         v
+------------------+
| Serialization    |
| Key + Value      |
+------------------+
         |
         v
+------------------+
| Partitioner      |
| Selects partition|
+------------------+
         |
         v
+------------------+
| Partition Leader |
| Appends record   |
+------------------+
         |
         v
+------------------+
| Replication      |
| Follower replicas|
+------------------+
         |
         v
+------------------+
| Producer receives|
| acknowledgement  |
+------------------+
         |
         v
+------------------+
| Consumer fetches |
| record           |
+------------------+
         |
         v
+------------------+
| Process + commit |
| offset           |
+------------------+
```

The exact durability guarantees depend on producer acknowledgements,
replication factor, in-sync replica configuration, and broker settings.

A successful producer acknowledgement and a consumer offset commit are
separate events:

-   A producer acknowledgement concerns acceptance of a record by the
    Kafka cluster.
-   A consumer offset commit records the consumer's progress.

Neither means that an unrelated downstream business operation has
completed unless the application explicitly coordinates that operation.

------------------------------------------------------------------------

# 6. Producers and Publishing

A producer is responsible for publishing records to Kafka.

## 6.1 Partition Selection

When publishing a record, the producer must determine which partition
should receive it.

Common approaches include:

### Key-Based Partitioning

The producer supplies a key, and the partitioner maps that key to a
partition.

This is useful when records with the same key need to be colocated and
ordered.

### Explicit Partition

The producer can specify the partition directly.

This gives the application control over placement but also makes it
responsible for partitioning decisions.

### No Key

When no key is provided, the producer's partitioner distributes records
according to its configured behavior.

The exact behavior depends on the client and partitioner configuration.
Modern Java producers commonly use a sticky partitioning strategy for
records without keys, improving batching efficiency.

## 6.2 Batching

Sending every record in a separate network request can be inefficient.

Kafka producers can batch multiple records destined for the same
partition into a single request.

Important producer settings include:

  -----------------------------------------------------------------------------
  Setting                                   Purpose
  ----------------------------------------- -----------------------------------
  `batch.size`                              Target maximum batch size in bytes

  `linger.ms`                               Maximum time to wait for additional
                                            records before sending a batch

  `compression.type`                        Compression algorithm used for
                                            record batches

  `buffer.memory`                           Approximate memory available to
                                            buffer records

  `max.in.flight.requests.per.connection`   Limits unacknowledged requests per
                                            connection
  -----------------------------------------------------------------------------

Batching improves throughput by reducing request overhead.

There is a trade-off: waiting to fill a batch can add some publishing
latency.

## 6.3 Producer Acknowledgements (`acks`)

The `acks` setting controls how many broker acknowledgements the
producer waits for before considering a request successful.

### `acks=0`

The producer does not wait for a broker acknowledgement.

This offers low acknowledgement latency but provides no broker
confirmation that the record was received.

### `acks=1`

The producer waits for the partition leader to acknowledge the write.

The leader may acknowledge before follower replicas have replicated the
record.

If the leader fails before replication, the record can be lost.

### `acks=all`

The producer waits for the write to be acknowledged by the current
in-sync replica set, subject to the broker's replication configuration.

This provides stronger durability when used with suitable replication
settings.

For example, a common reliability-oriented configuration uses:

``` properties
acks=all
```

Together with:

``` properties
replication.factor=3
min.insync.replicas=2
```

The exact behavior depends on the partition's in-sync replicas and
cluster health.

## 6.4 Producer Retries and Idempotence

A producer may retry a request if it encounters a transient error.

However, a retry can create duplicates if the broker wrote the record
but the acknowledgement was lost.

Kafka's idempotent producer feature uses producer IDs and sequence
numbers to allow the broker to detect and prevent duplicate writes
caused by producer retries within the supported producer session
semantics.

A common configuration is:

``` properties
enable.idempotence=true
```

Idempotent production prevents certain duplicate writes at the Kafka
producer/broker boundary. It does not automatically make arbitrary
external business operations exactly-once.

## 6.5 Producer Delivery Errors

A producer should distinguish between:

-   Retriable errors, where retrying may succeed.
-   Non-retriable errors, where the application must handle the failure.
-   Uncertain outcomes, where the producer cannot know whether a record
    was written.

Applications should monitor asynchronous send callbacks or equivalent
client delivery results rather than assuming that a call to publish
means the record has been stored.

------------------------------------------------------------------------

# 7. Consumers and Consumer Groups

Consumers read records from Kafka partitions.

Unlike a traditional queue, reading a record does not remove it.
Consumers track their progress using offsets.

## 7.1 Basic Consumer Operation

A consumer generally:

1.  Subscribes to one or more topics.
2.  Joins a consumer group.
3.  Receives partition assignments.
4.  Fetches records from assigned partitions.
5.  Processes the records.
6.  Commits offsets.

## 7.2 Consumer Groups

A consumer group allows multiple consumers to cooperate when consuming a
topic.

Each partition is assigned to at most one consumer in a group at a time.

Example:

``` text
Topic: orders
Partitions: P0, P1, P2, P3

Consumer Group: inventory-service

Consumer A -> P0, P1
Consumer B -> P2
Consumer C -> P3
```

The group distributes partitions among its members.

If a group has more consumers than partitions, some consumers will
remain idle because a partition cannot be concurrently assigned to
multiple members of the same group.

For example:

``` text
Topic: orders
Partitions: P0, P1

Consumer Group: inventory-service

Consumer A -> P0
Consumer B -> P1
Consumer C -> No partition
```

The maximum number of consumers actively assigned partitions at one time
is therefore limited by the number of partitions.

## 7.3 Multiple Consumer Groups

Different consumer groups can independently consume the same topic.

Example:

``` text
                    Topic: orders
                    +----+----+----+
                    | P0 | P1 | P2 |
                    +----+----+----+
                       |    |    |
              +--------+----+----+--------+
              |                           |
              v                           v
     Consumer Group A             Consumer Group B
     Inventory Service            Analytics Service

     Maintains its own            Maintains its own
     committed offsets            committed offsets
```

Inventory and Analytics can both read every record independently.

Within each group, consumers divide the partitions among themselves.

This is the main mechanism Kafka uses to support both:

-   Work distribution within one application.
-   Independent subscriptions by multiple applications.

## 7.4 Rebalancing

A rebalance is the process of redistributing partition assignments among
consumers in a group.

It can happen when:

-   A consumer joins the group.
-   A consumer leaves the group.
-   A consumer fails or stops sending heartbeats.
-   The subscribed topic's partition count changes.
-   Group membership or subscription metadata changes.

During a rebalance, partition ownership changes.

Depending on the assignment strategy and protocol, some consumption can
be paused while assignments are recalculated.

Frequent rebalances can reduce throughput and increase processing
delays.

Kafka supports eager and cooperative assignment approaches. Cooperative
rebalancing aims to reduce unnecessary partition revocation and
disruption.

## 7.5 Consumer Offset Management

A consumer's offset represents its progress through a partition.

Kafka stores committed offsets in an internal topic named:

``` text
__consumer_offsets
```

Consumers can commit offsets automatically or manually.

### Automatic Commit

With automatic commits enabled, the client periodically commits offsets.

This is convenient but can be unsafe if records have not actually
finished processing when the offset is committed.

For example:

1.  Consumer fetches records 10, 11, and 12.
2.  The consumer commits offset 13.
3.  The application crashes before processing record 12.
4.  After restarting, the consumer resumes at offset 13.

Record 12 may be skipped.

### Manual Commit

With manual commits, the application decides when to commit progress.

For reliable processing, an application generally commits only after the
relevant records have completed processing.

However, committing too early can cause message loss from the
application's perspective, while committing too late can cause duplicate
processing after a failure.

## 7.6 Resetting Offsets and Replay

Because records remain in Kafka according to retention policies, a
consumer can reset its offset to an earlier position and read records
again.

Common reset positions include:

-   Earliest: start from the earliest available retained offset.
-   Latest: start from the end of the log.
-   A specific offset or timestamp: start at a chosen position.

This is useful for:

-   Rebuilding a database projection.
-   Reprocessing events after fixing a bug.
-   Creating a new consumer application.
-   Recomputing analytics.

Resetting offsets changes a consumer group's progress. It does not
create another copy of the topic's data.

------------------------------------------------------------------------

# 8. Delivery Semantics and Reliability

Delivery semantics describe how records are handled when producers,
consumers, or brokers fail.

The main processing models are at-most-once, at-least-once, and
exactly-once.

## 8.1 At-Most-Once Processing

The consumer commits its offset before processing the record.

``` text
1. Fetch record.
2. Commit offset.
3. Process record.
```

If the consumer crashes after committing but before processing, the
record will not normally be read again by that group.

This avoids duplicate processing but can lose work.

## 8.2 At-Least-Once Processing

The consumer processes the record before committing its offset.

``` text
1. Fetch record.
2. Process record.
3. Commit offset.
```

If the consumer crashes after processing but before committing, it can
read and process the record again after restarting.

This avoids skipping successfully fetched work in many failure scenarios
but can create duplicates.

At-least-once processing is common when avoiding data loss is more
important than avoiding duplicate execution.

## 8.3 Exactly-Once Semantics

Exactly-once semantics aim to ensure that a record's processing result
is reflected once, even when failures occur.

Kafka provides transactional mechanisms for certain Kafka-to-Kafka
processing workflows.

However, exactly-once effects involving external systems such as
relational databases, payment providers, or HTTP APIs require additional
coordination.

Kafka transactions alone cannot atomically commit an arbitrary external
database transaction.

## 8.4 Idempotent Consumers

An idempotent operation produces the same final result when repeated.

For example, suppose a consumer receives:

``` text
PaymentCompleted(paymentId=5001)
```

Instead of blindly applying the operation, it can record the event ID in
a database table with a unique constraint.

``` sql
CREATE TABLE processed_events (
    event_id UUID PRIMARY KEY,
    processed_at TIMESTAMP NOT NULL
);
```

The consumer can use a database transaction to:

1.  Insert the event ID.
2.  Skip processing if the ID already exists.
3.  Apply the business changes.
4.  Commit both changes atomically.

This protects the business operation against duplicate delivery.

## 8.5 External Database Consistency

A common problem is coordinating Kafka offset commits with database
transactions.

Consider:

1.  Consumer reads a record.
2.  Consumer updates PostgreSQL.
3.  PostgreSQL commits.
4.  Consumer crashes before committing the Kafka offset.
5.  Kafka delivers the record again.

The database update may happen twice unless the consumer is idempotent.

A common solution is to combine:

-   Manual offset management.
-   Database transactions.
-   Idempotency keys or processed-event records.
-   Unique constraints.

For the reverse direction---writing to a database and publishing an
event---an outbox pattern is commonly used.

The application writes the business change and an outbox record in the
same database transaction. A separate publisher reads the outbox and
publishes the event to Kafka.

This avoids the dual-write problem where the database transaction
succeeds but publishing to Kafka fails, or vice versa.

------------------------------------------------------------------------

# 9. Replication and Fault Tolerance

Kafka replicates partitions across brokers to tolerate broker failures.

## 9.1 Replication Factor

The replication factor specifies how many copies of a partition should
exist across the cluster.

For example:

``` text
Topic: orders
Replication factor: 3

Partition 0:
  Broker 1 -> Replica
  Broker 2 -> Replica
  Broker 3 -> Replica
```

One replica is the leader, and the others are followers.

A replication factor of three means the partition has three replicas,
not three independent partitions.

## 9.2 Leader and Follower Replicas

Each partition has one leader replica.

The leader handles client reads and writes for that partition under the
normal leader-based replication model.

Follower replicas fetch data from the leader and replicate its log.

``` text
             Partition 0
                 |
          +------+------+
          |             |
          v             v
      +--------+    +--------+
      | Broker1|    | Broker2|
      | Leader |--->|Follower|
      +--------+    +--------+
          |
          | replication
          v
      +--------+
      | Broker3|
      |Follower|
      +--------+
```

If the leader becomes unavailable, Kafka can elect a new leader from
eligible replicas.

## 9.3 In-Sync Replicas (ISR)

The in-sync replica set contains replicas considered sufficiently caught
up with the leader according to Kafka's replication rules.

The ISR is important for durability and leader election.

With:

``` properties
acks=all
```

the producer waits for acknowledgement from the current in-sync replica
set, subject to the configured minimum ISR requirement.

## 9.4 `min.insync.replicas`

This broker or topic configuration specifies the minimum number of
in-sync replicas required for a write to be accepted when the producer
uses `acks=all`.

Example:

``` properties
replication.factor=3
min.insync.replicas=2
```

With three replicas and a minimum ISR of two, writes requiring
`acks=all` can continue while at least two replicas remain in sync.

If the ISR falls below the configured minimum, the broker rejects writes
that require that minimum.

This trades write availability for stronger durability guarantees.

## 9.5 Leader Failure

Suppose a partition has three replicas:

``` text
Broker 1: Leader
Broker 2: Follower
Broker 3: Follower
```

If Broker 1 fails, Kafka can elect an eligible in-sync follower as the
new leader.

Producers and consumers refresh metadata and communicate with the new
leader.

The exact availability and data-loss behavior depends on:

-   Which replicas were in sync.
-   The election policy.
-   Replication configuration.
-   Whether unclean leader election is permitted.

## 9.6 Unclean Leader Election

An unclean leader election allows an out-of-sync replica to become
leader when no in-sync replica is available.

This can restore availability but may result in data loss because the
new leader might not contain all records previously acknowledged by the
old leader.

For durability-sensitive workloads, unclean leader election is generally
disabled.

------------------------------------------------------------------------

# 10. Ordering and Message Processing

## 10.1 Ordering Guarantees

Kafka guarantees record order within a single partition.

It does not provide a total order across all partitions of a topic.

For example:

``` text
Partition 0:
  Offset 0 -> OrderCreated(101)
  Offset 1 -> OrderPaid(101)

Partition 1:
  Offset 0 -> OrderCreated(102)
  Offset 1 -> OrderPaid(102)
```

Each partition has its own independent ordering.

There is no guaranteed global order between Partition 0 and Partition 1.

## 10.2 Preserving Order for an Entity

Suppose events for a particular order must be processed in sequence:

``` text
OrderCreated(101)
OrderPaid(101)
OrderShipped(101)
```

Use the order ID as the record key:

``` text
Key: order-101
```

The producer's partitioner will normally route records with that key to
the same partition.

This allows those events to be consumed in partition order, assuming the
application processes them sequentially.

## 10.3 Parallel Processing and Ordering Trade-offs

More partitions allow more consumers in a group to work concurrently.

However, parallelism introduces an ordering trade-off.

For example:

-   One partition and one consumer: simple sequential processing.
-   Multiple partitions and multiple consumers: more parallelism, but no
    global order.
-   Key-based partitioning: ordering can be maintained for records
    sharing a key while different keys are processed in parallel.

## 10.4 Concurrent Processing Within a Consumer

Even when a consumer reads records in partition order, an application
can break processing order by dispatching records to independent worker
threads.

For example:

``` text
Consumer fetches:
  Record A
  Record B
  Record C

Application dispatches:
  Worker 1 -> Record A
  Worker 2 -> Record B
  Worker 3 -> Record C
```

The records may finish in a different order.

If order matters, the application must preserve sequential processing
for the relevant partition or entity.

------------------------------------------------------------------------

# 11. Retention, Compaction, and Replay

One of Kafka's most important characteristics is that consuming a record
does not normally delete it.

Kafka stores records according to topic retention policies.

## 11.1 Time-Based Retention

A topic can retain records for a configured period.

For example:

``` properties
retention.ms=604800000
```

This represents seven days.

After the retention period, eligible old log segments can be removed.

Retention is based on log segments and cleanup behavior, so deletion is
not necessarily performed at the exact millisecond a record reaches its
expiration time.

## 11.2 Size-Based Retention

A topic can also limit the amount of data retained.

For example:

``` properties
retention.bytes=10737418240
```

This represents approximately 10 GiB per partition.

When the configured limit is exceeded, older log segments become
eligible for deletion.

## 11.3 Log Compaction

Log compaction is another retention strategy.

Instead of retaining every historical update forever, Kafka can retain
the latest value for each key.

Example:

``` text
Offset 0: user-1 -> name=Alice
Offset 1: user-2 -> name=Bob
Offset 2: user-1 -> name=Alice Smith
Offset 3: user-2 -> name=Robert
```

After compaction, the log can retain the latest record for each key:

``` text
user-1 -> name=Alice Smith
user-2 -> name=Robert
```

Compaction is asynchronous, so old records may remain until the cleaner
processes the relevant log segments.

A record with a null value and a non-null key is commonly used as a
tombstone to indicate deletion of that key.

Tombstones are retained for a configured period before they can be
removed during compaction.

## 11.4 Replay

Consumers can reread retained records by resetting their offsets.

For example, if an analytics application has a processing bug, it can
reset its consumer group to an earlier offset and recompute its results.

Replay is useful for:

-   Recovering from processing bugs.
-   Rebuilding materialized views.
-   Creating new downstream applications.
-   Recomputing analytics.
-   Migrating data.

Replay is limited by the topic's retention and compaction policies. A
compacted topic does not necessarily preserve every historical version
of every key.

------------------------------------------------------------------------

# 12. Kafka Transactions and Exactly-Once Processing

Kafka supports transactions that allow a producer to write records to
multiple partitions atomically.

Transactions are particularly useful for stream processing workflows.

## 12.1 The Problem with Consume-Process-Produce

Consider a service that:

1.  Consumes an event from an input topic.
2.  Processes the event.
3.  Publishes a result to an output topic.
4.  Commits the input offset.

Without coordination, failures can cause inconsistent outcomes.

For example:

-   The output record is published.
-   The consumer crashes before committing the input offset.
-   The input record is consumed again.
-   The output record is published again.

This can create duplicate output records.

## 12.2 Kafka Transactions

Kafka transactions allow a producer to atomically:

-   Publish records to multiple Kafka partitions.
-   Commit consumed offsets as part of the same transaction.

This supports atomic consume-process-produce workflows when both the
input offsets and output records are handled through Kafka's
transactional mechanisms.

Conceptually:

``` text
Begin Transaction
      |
      v
Read input record
      |
      v
Process record
      |
      v
Write output record
      |
      v
Add input offset to transaction
      |
      v
Commit Transaction
```

If the transaction aborts, its output records are not visible to
consumers using the appropriate isolation level.

## 12.3 Transactional Producer

A producer uses a transactional ID to identify its transactional
session.

Example configuration:

``` properties
transactional.id=order-processor-1
```

The producer initializes transactions and can begin, commit, or abort
them.

Transactional IDs also allow Kafka to handle producer recovery and
fencing of older producer instances using the same transactional
identity.

## 12.4 `read_committed`

Consumers can use:

``` properties
isolation.level=read_committed
```

This ensures they only return records from committed transactions.

With the default `read_uncommitted` isolation level, consumers can also
see records from aborted transactions.

## 12.5 Scope of Exactly-Once Semantics

Kafka's transactional guarantees apply to Kafka operations within the
transaction.

They do not automatically include arbitrary external side effects.

For example, a Kafka transaction cannot atomically include:

-   A PostgreSQL transaction.
-   An HTTP request to a payment provider.
-   Sending an email.
-   Writing to an unrelated external system.

For external systems, use idempotency, transactional outbox/inbox
patterns, or other coordination mechanisms.

------------------------------------------------------------------------

# 13. Kafka Cluster Architecture and Metadata

## 13.1 Broker Metadata

Kafka clients need metadata to know:

-   Which brokers are available.
-   Which partitions belong to a topic.
-   Which broker is the leader for each partition.
-   Which replicas exist.

A producer typically obtains metadata before publishing records.

It then sends each record batch directly to the broker that leads the
selected partition.

Consumers also use metadata to locate partition leaders.

## 13.2 KRaft Mode

Modern Kafka deployments use KRaft (Kafka Raft) mode for metadata
management.

KRaft replaces the older ZooKeeper-based architecture.

A KRaft cluster has controller nodes responsible for managing metadata
and coordinating cluster operations.

Controllers can operate as a quorum, allowing metadata to remain
available despite certain controller failures.

## 13.3 Controller vs Partition Leader

These are different roles.

  Role                 Responsibility
  -------------------- ---------------------------------------------------
  Controller           Manages cluster metadata and coordination
  Partition leader     Handles reads and writes for a specific partition
  Partition follower   Replicates data from the partition leader

A broker can host partition leaders and followers while also
participating in the controller quorum, depending on the deployment
configuration.

## 13.4 Broker Discovery and Client Connections

A Kafka client bootstraps using one or more configured broker addresses.

The bootstrap servers are used to discover cluster metadata.

After obtaining metadata, the client communicates with the appropriate
brokers for partition operations.

The bootstrap server does not have to be the broker that ultimately
handles every record.

------------------------------------------------------------------------

# 14. Performance and Scalability

Kafka is designed for high-throughput distributed event streaming.

Its performance depends on partitioning, batching, replication, disk
behavior, compression, and consumer processing.

## 14.1 Horizontal Scalability

Kafka scales through:

-   Adding brokers.
-   Increasing partition counts where appropriate.
-   Distributing partitions across brokers.
-   Adding consumers to consumer groups.
-   Scaling downstream processing.

Adding brokers alone does not necessarily redistribute existing
partition data. Partition reassignment may be required.

## 14.2 Partition Count

Partitions determine the maximum number of consumers in a group that can
actively own partitions concurrently.

For example:

``` text
Topic partitions: 6
Consumer group members: 3

Each consumer can receive approximately 2 partitions.
```

Partition assignment is not necessarily perfectly even in every
configuration.

Increasing partition count can improve parallelism but also increases
operational overhead.

It can also affect key-to-partition mapping and therefore ordering
assumptions.

## 14.3 Batching and Compression

Kafka improves throughput by batching records and compressing record
batches.

Common compression options include:

-   `gzip`
-   `snappy`
-   `lz4`
-   `zstd`

Compression can reduce network traffic and disk usage at the cost of CPU
consumption.

The best choice depends on workload characteristics and latency
requirements.

## 14.4 Sequential I/O and Log Segments

Kafka stores partition data as append-only log segments.

New records are appended to the active segment.

Older segments can be retained, deleted, or compacted according to topic
configuration.

Append-oriented storage and batching help Kafka achieve efficient disk
and network utilization.

## 14.5 Consumer Lag

Consumer lag measures how far a consumer group is behind the end of a
partition log.

Conceptually:

``` text
Consumer lag = Log end offset - Consumer committed offset
```

The exact metric can vary depending on whether a monitoring tool uses
committed offsets, consumer position, and the broker's high watermark or
log end offset.

High or continuously increasing lag can indicate:

-   Consumers are too slow.
-   There are insufficient consumers or partitions.
-   Downstream dependencies are slow.
-   The producer rate exceeds processing capacity.
-   Consumers are repeatedly failing or rebalancing.

## 14.6 Backpressure

Kafka consumers control how quickly they fetch and process records.

Applications should avoid fetching or buffering more records than they
can handle.

Backpressure strategies include:

-   Limiting records fetched per poll.
-   Controlling application worker concurrency.
-   Pausing partitions when downstream processing is saturated.
-   Monitoring consumer lag.
-   Scaling consumers when additional partitions are available.

Kafka does not automatically make a slow downstream database faster.
Consumer applications must manage their processing capacity.

------------------------------------------------------------------------

# 15. Kafka Connect and Kafka Streams

Kafka is often used together with additional tools for data integration
and stream processing.

## 15.1 Kafka Connect

Kafka Connect is a framework for moving data between Kafka and external
systems.

It supports two main connector types:

### Source Connector

Reads data from an external system and publishes it to Kafka.

Example:

``` text
PostgreSQL
    |
    v
Source Connector
    |
    v
Kafka Topic
```

### Sink Connector

Consumes records from Kafka and writes them to an external system.

Example:

``` text
Kafka Topic
    |
    v
Sink Connector
    |
    v
Elasticsearch
```

Kafka Connect supports distributed execution and connector task
management.

It reduces the need to write custom producer and consumer applications
for common integration tasks.

## 15.2 Kafka Streams

Kafka Streams is a Java library for building stream-processing
applications.

It allows applications to:

-   Transform records.
-   Filter records.
-   Aggregate events.
-   Join streams.
-   Maintain state.
-   Build materialized views.
-   Write processed results to other topics.

Example:

``` text
orders topic
     |
     v
Kafka Streams Application
     |
     +--> Filter valid orders
     |
     +--> Group by customer
     |
     +--> Aggregate order totals
     |
     v
customer-order-totals topic
```

Kafka Streams applications can maintain local state stores and use Kafka
topics to back up state for fault recovery.

Kafka Streams is a library rather than a separate broker.

------------------------------------------------------------------------

# 16. Monitoring and Operational Concerns

Kafka should be monitored to detect broker failures, replication
problems, consumer bottlenecks, and storage pressure.

## Important Metrics

  -----------------------------------------------------------------------
  Metric                              What it indicates
  ----------------------------------- -----------------------------------
  Consumer lag                        How far consumers are behind

  Messages in / bytes in              Incoming traffic

  Messages out / bytes out            Outgoing traffic

  Under-replicated partitions         Partitions with replicas that are
                                      not sufficiently caught up

  Offline partitions                  Partitions without an available
                                      leader

  ISR shrink rate                     Replicas repeatedly leaving the
                                      in-sync set

  Request latency                     Broker request processing delays

  Disk utilization                    Storage pressure

  Network throughput                  Broker network load

  Rebalance frequency                 Consumer group instability
  -----------------------------------------------------------------------

## Common Problems

### Increasing Consumer Lag

Possible causes:

-   Slow processing.
-   Insufficient consumer capacity.
-   Too few partitions for the desired parallelism.
-   Slow downstream dependencies.
-   Repeated rebalances.

Possible solutions:

-   Optimize processing.
-   Increase consumer group size if partitions permit.
-   Increase partitions when appropriate.
-   Improve downstream throughput.
-   Investigate failures and rebalances.

### Under-Replicated Partitions

This indicates that some replicas are not sufficiently caught up.

Possible causes:

-   Broker failure.
-   Network problems.
-   Slow disks.
-   Insufficient broker resources.

### Offline Partitions

An offline partition has no available leader.

This means clients cannot normally read from or write to that partition
until leadership is restored.

Investigate broker availability, replica health, and election
configuration.

### Disk Capacity Problems

Kafka retains records according to retention policies.

If storage is insufficient, brokers can become unhealthy or fail to
accept writes.

Monitor disk usage and configure retention based on storage capacity and
replay requirements.

------------------------------------------------------------------------

# 17. Kafka vs RabbitMQ

Kafka and RabbitMQ are both used for asynchronous communication, but
their underlying models differ.

  -----------------------------------------------------------------------
  Aspect                  Kafka                   RabbitMQ
  ----------------------- ----------------------- -----------------------
  Primary model           Distributed event       Message broker
                          streaming               

  Data organization       Topics and partitions   Exchanges and queues

  Message storage         Retained partition logs Queue-based storage and
                                                  delivery

  Consumption             Consumers track offsets Consumers receive queue
                                                  deliveries

  Multiple subscribers    Independent consumer    Separate queues bound
                          groups                  to exchanges

  Work distribution       Consumer groups         Competing consumers

  Replay                  Native offset-based     Limited compared with
                          replay                  Kafka; streams provide
                                                  replay

  Routing                 Topic and partition     Direct, fanout, topic,
                          selection               and headers exchanges

  Ordering                Within a partition      Queue ordering subject
                                                  to delivery and
                                                  processing behavior

  Retention               Time-, size-, or        Typically removed after
                          compaction-based        acknowledgement or
                                                  expiration

  Typical strengths       Event streaming,        Task queues, flexible
                          replay, high-throughput routing, asynchronous
                          pipelines               service messaging
  -----------------------------------------------------------------------

## When to Choose Kafka

Kafka is a good choice when you need:

-   Long-term event retention.
-   Event replay.
-   High-throughput event streaming.
-   Multiple independent applications consuming the same event history.
-   Distributed data pipelines.
-   Stream processing.
-   Scalable partition-based processing.

## When to Choose RabbitMQ

RabbitMQ is a good choice when you need:

-   Flexible message routing.
-   Task queues and work distribution.
-   Asynchronous job processing.
-   Message acknowledgements and retry workflows.
-   Routing based on headers or routing-key patterns.
-   Traditional broker-based service communication.

## Can They Be Used Together?

Yes.

For example, RabbitMQ can handle operational task distribution while
Kafka stores the event stream used by analytics and downstream data
pipelines.

However, using both introduces additional infrastructure and consistency
concerns. It should be justified by distinct requirements rather than
added automatically.

------------------------------------------------------------------------

# 18. Common Use Cases

## 18.1 Event-Driven Microservices

Services publish domain events to Kafka, and independent applications
consume them.

Example:

``` text
Order Service
     |
     | OrderCreated
     v
Kafka: orders
     |
     +--> Inventory Service
     |
     +--> Notification Service
     |
     +--> Analytics Service
```

This decouples producers from consumers and allows new consumers to be
introduced without changing the producer.

## 18.2 Event Sourcing

In event sourcing, changes to application state are represented as a
sequence of events.

For example:

``` text
AccountOpened
MoneyDeposited
MoneyWithdrawn
MoneyDeposited
```

The current state can be reconstructed by replaying the events.

Kafka can serve as an event log in some architectures, but event
sourcing requires additional design decisions around event schemas,
aggregate ordering, retention, snapshots, and consistency.

Kafka is not automatically a complete event-sourcing framework.

## 18.3 Real-Time Analytics

Applications publish activity events:

``` text
PageViewed
ProductClicked
PurchaseCompleted
```

Stream-processing applications aggregate these events to produce metrics
and analytics.

## 18.4 Data Integration

Kafka can act as a central event pipeline between databases, services,
and analytical systems.

Kafka Connect and change data capture (CDC) tools can capture database
changes and publish them to Kafka.

## 18.5 Log and Activity Aggregation

Applications and infrastructure components can publish logs and activity
records to Kafka.

Downstream systems can consume and process those streams.

## 18.6 Database Change Data Capture

CDC tools can capture inserts, updates, and deletes from database
transaction logs and publish them to Kafka.

For example:

``` text
PostgreSQL
    |
    v
CDC Connector
    |
    v
Kafka: database-changes
    |
    +--> Search Index
    |
    +--> Analytics Database
    |
    +--> Cache Updater
```

This allows downstream systems to react to database changes without
repeatedly querying the source database.

------------------------------------------------------------------------

# 19. Key Concepts Summary

Kafka is a distributed event streaming platform built around durable,
partitioned logs.

Its core architecture consists of:

-   **Broker:** A Kafka server responsible for storing and serving
    partition data.
-   **Topic:** A named stream of records.
-   **Partition:** An ordered log that provides parallelism and
    replication.
-   **Offset:** A record's position within a partition.
-   **Producer:** Publishes records to topics.
-   **Consumer:** Reads records from topics.
-   **Consumer Group:** Coordinates multiple consumers that divide
    partition assignments.
-   **Leader Replica:** Handles reads and writes for a partition.
-   **Follower Replica:** Replicates data from the partition leader.
-   **ISR:** The set of replicas considered sufficiently caught up with
    the leader.
-   **Controller:** Manages cluster metadata and coordination.
-   **Retention:** Determines how long records remain available.
-   **Compaction:** Retains the latest value for each key rather than
    every historical update.
-   **Consumer Lag:** Measures how far a consumer group is behind the
    partition log.
-   **Kafka Transaction:** Atomically coordinates Kafka writes and, when
    configured, consumed offset commits.

Understanding these concepts provides the foundation for designing
scalable and fault-tolerant event-driven systems with Kafka.

## Questions You Should Be Able to Answer

After studying this document, you should be able to explain:

1.  What is the difference between a Kafka topic and a partition?
2.  Why does Kafka use partitions?
3.  What is an offset, and how does a consumer use it?
4.  How do multiple consumer groups consume the same topic
    independently?
5.  What happens when a consumer group has more consumers than
    partitions?
6.  What triggers a consumer group rebalance?
7.  How does Kafka preserve ordering?
8.  How does a producer determine which partition receives a record?
9.  What is the difference between `acks=0`, `acks=1`, and `acks=all`?
10. What is the purpose of the in-sync replica set?
11. What happens when a partition leader fails?
12. How do retention and log compaction differ?
13. How can a consumer replay previously processed records?
14. What is the difference between at-most-once and at-least-once
    processing?
15. How does Kafka's idempotent producer prevent duplicate writes?
16. What problem do Kafka transactions solve?
17. Why do Kafka transactions not automatically guarantee exactly-once
    effects in an external database?
18. What is consumer lag, and what can cause it to increase?
19. What are Kafka Connect and Kafka Streams?
20. When would you choose Kafka over RabbitMQ?

If you can answer these questions and understand the mechanisms behind
them, you will have a solid foundation for using Kafka in real-world
distributed systems.
