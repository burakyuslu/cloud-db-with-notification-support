# Cloud Database with Notification Support

This project was developed as part of the **Cloud Databases Praktikum** at the Technical University of Munich.

For a complete overview of the project’s motivation, design, implementation, and evaluation, please refer to [Report.pdf](./Report.pdf) in the repository root.

---

## Project Overview

This project implements a distributed cloud database system with persistent and scalable storage, supporting key-value operations (put, update, get, delete) across multiple servers. The architecture leverages replication and parallelization to ensure high availability, fault tolerance, and efficient throughput. The client service enables users to interact with the distributed servers, while various cache eviction strategies (FIFO, LRU, LFU) optimize performance for large-scale workloads.

A key feature of the system is its notification subsystem based on a publish-subscribe pattern. Clients can subscribe to specific key-value pairs and are automatically notified when those values change (creation, update, deletion). Subscriber metadata is persisted and replicated across the system to ensure resilience against server failures and restarts. The impact of this notification feature—as well as other configurable parameters like cache size, client/server count, and eviction strategy—was thoroughly benchmarked and analyzed in the report, demonstrating the system’s robust scalability and minimal performance overhead due to notifications.

---

**Authors:**  
- Ziya Mukhtarov  
- Emir Öztoprak  
- Burak Yiğit Uslu
