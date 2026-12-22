# OJ 判题系统 minikube 部署技术方案

> 本文是一份**技术介绍**，阐述 OJ 判题系统在 minikube 上的整体架构与关键设计：微服务上云、minikube 判题池、判题动态扩容。
> 具体部署步骤见 [K8s部署全流程.md](./K8s部署全流程.md)，本文侧重「为什么这样设计」。

---

## 1. 背景与目标

OJ 判题系统原本在宿主机上以「应用进程调 docker CLI 起临时容器池」的方式执行判题：每来一个提交，`oj-judge` 就通过 Docker 命令拉起一个 `eclipse-temurin` 容器编译运行用户代码，跑完再销毁。这套方案存在两个问题：

1. **隔离与安全依赖宿主机 Docker**，判题进程与应用进程耦合在同一台机器上，恶意提交可能影响宿主。
2. **扩容粒度粗、冷启动慢**，高峰期靠堆积容器池，资源利用率低、弹性差。

改造目标是把系统整体搬到 minikube，并把判题执行下沉为独立的 `judge-worker`，用 **Kubernetes Pod/Job 本身作为隔离与调度单元**，彻底摆脱「应用进程嵌套调 docker」的中间层。

---

## 2. 微服务上云

### 2.1 服务拆分

系统是 Spring Cloud 微服务架构，共 **5 个平台微服务 + 1 个独立判题执行器**：

| 服务 | 职责 | 说明 |
|---|---|---|
| `oj-gateway` | 网关 | 统一入口、路由、登录 token 校验、白名单 |
| `oj-system` | 系统服务 | 题目/考试/管理端用户等后台管理 |
| `oj-friend` | 学员端 | 用户注册登录、题目浏览、代码提交 |
| `oj-judge` | 判题结果服务 | 消费判题结果队列并落库 |
| `oj-job` | 定时任务 | 对接 xxl-job 的调度执行器 |
| `oj-judge-worker` | **判题执行器** | 独立部署，负责编译、运行、比对用户代码 |

判题执行器从 `oj-judge` 中拆出、独立成 `oj-judge-worker`，是本次改造的核心：它不再承担任何业务/落库职责，只做「拿任务 → 判题 → 回传结果」这一件 CPU/内存敏感的事。

### 2.2 中间件外部化

MySQL / Redis / RabbitMQ / Nacos / Elasticsearch / xxl-job-admin 等中间件**不部署进 K8s**，继续用宿主机上 `docker-compose` 起的既有实例（见 `docker-compose.yml`）。这样做的取舍：

- **优点**：中间件有状态、有持久化，留在集群外便于备份和复用，也避免在单节点 minikube 里抢占判题所需的 CPU/内存。
- **代价**：Pod 访问宿主机中间件要走 `host.minikube.internal` 这一特殊域名（minikube CoreDNS 已内置，解析到宿主机），而非集群内 Service DNS。

平台微服务通过 **Nacos** 只做**配置中心**，启动时从 Nacos 拉取数据源、MQ、OSS 等共享配置；**服务注册与负载均衡不再依赖 Nacos**，改由 Kubernetes 原生 Service 承担——每个业务服务暴露 ClusterIP Service，网关及内部调用统一走 `http://<service>:<port>` 的集群 DNS 转发（详见 [服务转发方案改造与技术权衡](./服务转发方案改造与技术权衡.md)）。

### 2.3 命名空间隔离

按「是否执行不可信代码」把负载拆成两个命名空间：

| 命名空间 | 内容 | 生命周期 |
|---|---|---|
| `oj-platform` | 5 个平台微服务 | 常驻 |
| `oj-judge-exec` | judge-worker Pod 池 + 临时 Job | 常驻 + 按需 |

判题执行与业务服务在 namespace 层面物理隔离，为后续施加更严格的 NetworkPolicy / RuntimeClass 预留边界。

### 2.4 镜像与运行时

- 平台微服务镜像用 **JRE**（`eclipse-temurin:17-jre-alpine`），不参与编译，`ENTRYPOINT` 带 `-Dfile.encoding=UTF-8`（规避 Windows/本地 Nacos 中文配置解析问题）。
- `judge-worker` 镜像用 **JDK**（`eclipse-temurin:17-jdk-alpine`），必须带 `javac`/`java`，并以非 root 用户运行。
- minikube 新版默认 **containerd 运行时**，镜像统一走 `minikube image build` 直接构建进集群，`imagePullPolicy: IfNotPresent` 即可拉到，**无需外部镜像仓库**。

### 2.5 服务间转发：K8s Service 原生 DNS

早期方案沿用 Spring Cloud 标准做法：各服务注册到 Nacos，网关用 `lb://service-name` 通过 Spring Cloud LoadBalancer 做客户端负载均衡。本次改造将其收敛为**平台原生能力**：

- 每个对外消费的业务服务暴露一个 **ClusterIP Service**（当前 `oj-system:9201`、`oj-friend:9204`）；
- 网关路由改为 `http://oj-system:9201`、`http://oj-friend:9204` 这类 **Service DNS 短名**（同 namespace 内可解析）；
- 去掉 `spring-cloud-starter-alibaba-nacos-discovery`、`spring-cloud-starter-loadbalancer`、`spring-cloud-starter-openfeign` 依赖，Nacos 退化为纯配置中心。

这样滚动更新、故障摘除由 K8s 的 Endpoints 控制器依据 readinessProbe 自动完成，不再依赖 Nacos 心跳注册；代价是丢失了「多环境可移植的服务发现」能力，本地开发需改走 `kubectl port-forward`。

---

## 3. minikube 判题池

### 3.1 设计思想：去 Docker 嵌套

改造前，判题 = 应用进程调宿主机 docker CLI 起容器。改造后，**Kubernetes Pod 本身就是隔离单元**，判题直接在 `judge-worker` Pod 内完成：

```
旧：oj-judge ──docker CLI──> 临时 eclipse-temurin 容器（编译+运行）
新：judge-worker Pod ──直接 javac/java──> 用户代码（Pod 内，cgroup+namespace 隔离）
```

每个 `judge-worker` Pod 有独立的 cgroup 与 network namespace，`JudgeExecutor` 在 Pod 内直接调用 `javac`/`java` 编译运行用户代码，不再需要任何嵌套容器。

### 3.2 双运行形态

`judge-worker` 同一个镜像、同一份判题代码，通过环境变量 `JUDGE_WORKER_MODE` 切换两种形态：

| 形态 | 触发条件 | 行为 |
|---|---|---|
| **consumer（常驻）** | `mode=consumer`（默认） | `@RabbitListener` 持续监听判题队列，随取随判，属于常驻 Pod 池 |
| **job（一次性）** | `mode=job` | `CommandLineRunner` 拉取若干条（默认 1）处理完即退出，属于临时补位 Job |

两种形态共用同一个 `JudgeExecutor`，判题逻辑完全一致。

### 3.3 判题池（Pod 池兜底）

`oj-judge-exec` 下常驻一个 `Deployment`（`replicas: 3`），运行 `consumer` 形态的 judge-worker。它构成**预热好的判题池**：

- 3 个 Pod 常驻、JVM 已启动，队列里来任务立刻消费，**规避了 JVM/javac 冷启动延迟**（这是判题延迟的大头）。
- 每个 Pod 资源受限：`requests 250m/256Mi`，`limits 1C/512Mi`，防止恶意提交吃满节点。

### 3.4 安全隔离

`judge-worker` Pod 在 `securityContext` 上做了多重收紧：

- `allowPrivilegeEscalation: false`，`capabilities.drop: [ALL]` 丢弃全部 Linux capabilities；
- `seccompProfile: RuntimeDefault` 启用默认系统调用过滤；
- 非 root 用户运行。

配合 `JudgeExecutor` 内的第一道防线（`-Xmx` 限制堆、`waitFor` 超时），形成「应用层 + 容器层」双层防护。需要更强隔离时可给 `oj-judge-exec` 指定 gVisor/Kata 的 RuntimeClass。

---

## 4. 判题动态扩容

判题负载有典型的「潮汐」特征：平时零散提交，考试/竞赛时瞬间暴涨。单一常驻池「平时浪费、高峰不够」，因此采用**混用策略**：

> **Pod 池兜底 + 高峰按队列深度临时扩 Job**

### 4.1 扩容机制（KEDA ScaledJob）

扩容由 **KEDA** 驱动，声明一个 `ScaledJob`（注意是 ScaledJob 而非 ScaledObject，因为要创建**一次性 Job** 而不是横向扩 Deployment 副本）：

- **触发器**：`rabbitmq` 类型，监控 `oj.judge.queue` 的 `QueueLength`，阈值 `10`；
- **动作**：队列深度超过 10 时，KEDA 按需拉起 judge-worker Job 补位；Job 用 `job` 形态，拉取 1 条处理完自动退出；
- **上限**：`maxReplicaCount: 20`，避免无限制拉起打爆单节点；
- **清理**：`ttlSecondsAfterFinished: 300`，Job 完成后 5 分钟自动回收。

### 4.2 为什么「扩 Job」而非「扩 Pod 副本」

- 扩 **Deployment 副本**（常驻 consumer）适合「持续高负载」，但判题高峰是**脉冲式**的，扩出来的常驻 Pod 在低峰期就是浪费；
- 扩 **Job** 则是「按次租用」：队列深了临时起一批，处理完即退出回收，天然匹配脉冲负载；
- 常驻池（3 副本）负责平滑的基线流量，Job 负责削峰，二者互补。

### 4.3 完整判题链路（端到端）

```
用户提交代码
  │
  ▼
oj-gateway（token 校验）→ oj-friend（写 pending 记录 + 发任务）
  │
  ▼
RabbitMQ 判题队列 oj.judge.queue
  │
  ├──(基线) judge-worker Pod 池（consumer，常驻 3 副本）
  └──(高峰) KEDA 检测队列深度>10 → 拉起临时 judge-worker Job
        │
        ▼
  judge-worker 在 Pod 内：javac 编译 → java -Xmx 运行 → 比对输出
        │
        ▼
RabbitMQ 结果队列 oj.judge.result.*（worker 不直连 MySQL）
        │
        ▼
oj-judge 的 JudgeResultConsumer 落库
  （tb_user_submit.status 由 2→0/1，tb_judge_mq_consume_log 记录消费结果）
```

关键点：**判题 worker 完全不直连 MySQL**，判完只往结果队列发一条消息，由平台侧的 `oj-judge` 负责落库。这样判题 Pod 可以被随时伸缩/销毁，不持有任何数据库连接或状态，扩缩容无副作用。

---

## 5. 与 Docker Compose 单机版对比

在 minikube 化之前，系统已有一套基于 Docker Compose 的单机部署形态（根目录 `docker-compose.yml`）。二者并非「新方案完全替代旧方案」，而是**分层复用**：

- **中间件层**：两套方案完全一致，都是宿主机 `docker compose up -d` 起 MySQL/Redis/RabbitMQ/Nacos/ES/Kibana/xxl-job-admin；minikube 版只是通过 `host.minikube.internal` 访问它们。
- **应用层**：单机版把 5 个平台微服务用 `java -jar`（或 IDE）直接跑在宿主机；minikube 版把它们封装成 Deployment 跑在 Pod 里。
- **判题层**：变化最大。单机版由 `oj-judge` 调宿主机 docker CLI 起临时容器；minikube 版由独立 `judge-worker` Pod/Job 直接编译运行。

核心差异对比：

| 维度 | Docker Compose 单机版 | minikube 版 |
|---|---|---|
| 应用载体 | 宿主机 JVM 进程（`java -jar`） | K8s Pod（Deployment） |
| 判题执行 | oj-judge 调 docker CLI 起临时容器 | judge-worker Pod 内直接 javac/java |
| 判题隔离 | 依赖临时 docker 容器 | Pod 的 cgroup + namespace + seccomp |
| 弹性扩容 | 手动堆积/复用容器池 | KEDA 按队列深度自动扩 Job |
| 冷启动 | 每次判题新起容器 | 常驻池预热 + 临时 Job 补位 |
| 服务编排 | 无（进程手工管理） | Deployment/Service 声明式管理 |
| 资源利用率 | 低（池常驻或频繁起停） | 高（基线池 + 按需 Job） |
| 适用场景 | 本地开发、单机演示 | 验证 K8s 部署形态、向生产演进 |

取舍总结：

- **单机版**胜在简单直接：`docker compose up` + `mvn spring-boot:run` 就能跑，无需理解 K8s 概念，适合快速开发联调。但它把「判题隔离」交给了对宿主 docker 的依赖，扩容只能靠手工起容器，弹性不足。
- **minikube 版**胜在把判题真正变成可弹性调度的 K8s 工作负载：隔离与调度交给 K8s 原生能力，扩容自动化，代码与部署形态更接近生产。代价是引入 minikube/KEDA 等额外组件，以及 `host.minikube.internal` 这类网络细节。

一句话：单机版是「开发期的最小可用形态」，minikube 版是「面向生产的部署形态演练」，两者共享同一套中间件与业务代码。

---

## 6. 设计权衡小结

| 决策 | 取舍 |
|---|---|
| 中间件不进 K8s | 省资源、易备份；代价是走 `host.minikube.internal` 特殊域名 |
| Pod 替代 docker 嵌套 | 隔离与调度交给 K8s 原生能力，去一层中间层 |
| worker 双形态（consumer/job） | 一份代码同时支撑常驻池与临时 Job，维护成本最低 |
| 结果走 MQ 而非直连 DB | worker 无状态、可随时销毁；牺牲一点链路长度换弹性 |
| KEDA 扩 Job 而非扩副本 | 匹配脉冲负载，低峰不浪费 |
| 服务转发走 K8s Service DNS | 滚动更新/故障摘除更可靠、去一层注册中心；代价是牺牲多环境可移植性，本地联调走 port-forward |

---

## 7. 后续演进方向

- **更强隔离**：minikube 启用 gVisor/Kata 运行时，为 `oj-judge-exec` 指定 RuntimeClass，把「进程级」隔离升级为「沙箱级」。
- **编译与运行分档超时**：当前 `time_limit` 同时控制编译与运行，而 JVM 冷启动慢，建议将编译超时改为固定且更宽的值，运行超时才用题目限定。
- **多节点判题池**：minikube 单节点仅用于开发验证；生产可换多节点 K8s，让判题池跨节点弹性分布。
- **多语言支持**：当前仅 Java（`language=0`），架构上 `JudgeExecutor` 可扩展为按语言分发到不同编译/运行命令。
