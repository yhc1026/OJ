# OJ 判题系统 K8s（minikube）部署全流程

> 本文档说明如何把 OJ 判题系统整体部署到 minikube，并把判题执行下沉到独立的 `judge-worker`（Kubernetes Job / Pod），替代原先「宿主机 docker 容器池」方案。
>
> **本版适配**：minikube 使用 **containerd 运行时**（新版本默认），镜像构建统一走 `minikube image build`，不再依赖 `docker-env`。命令行以 **Windows PowerShell** 为例（`kubectl` / `mvn` / `minikube` 命令本身在 bash 下同样可用）。

---

## 1. 架构概览

改造后的判题链路（中间件仍使用集群外已有实例）：

```
用户提交
  → oj-friend 发判题任务 → RabbitMQ (oj.judge.exchange / oj.judge.queue)
        │
        ├─(常态) judge-worker Pod 池（Deployment 常驻）消费 → 容器内 编译+运行+比对
        │
        └─(高峰) KEDA 检测队列深度超阈值 → 创建临时 judge-worker Job 补位
        │
        ▼
  judge-worker 发结果 → RabbitMQ 结果队列 (oj.judge.result.*)
        │
        ▼
  oj-judge 的结果消费者落库（tb_user_submit / tb_judge_mq_consume_log）
```

K8s 内两个命名空间：

| 命名空间 | 内容 | 生命周期 |
|---|---|---|
| `oj-platform` | oj-gateway / oj-friend / oj-judge / oj-system / oj-job | 常驻 |
| `oj-judge-exec` | judge-worker Pod 池 + 临时 Job | 常驻 + 按需 |

---

## 2. 前置准备

### 2.1 启动 minikube

```powershell
minikube start --driver=docker --cpus=4 --memory=8192
minikube status
```

> - 判题是 CPU/内存敏感场景，建议至少 4C8G。
> - 新版本 minikube 默认使用 **containerd 运行时**。本文档的镜像构建方式（`minikube image build`）同时兼容 docker / containerd / cri-o 三种运行时，无需关心底层是哪种。
> - 确认运行时：`minikube profile list` 或 `minikube status` 会显示 runtime；只要不是必须切回 docker，就不用改。

### 2.2 外部中间件

以下组件**不部署进 K8s**，继续使用宿主机/已有实例，并保证从 minikube 节点内可访问：

- Nacos（仅配置中心，默认 `8848`）
- RabbitMQ（判题队列 + 结果队列，默认 `5672`）
- MySQL / Redis / Elasticsearch（通过 Nacos 共享配置 `common-datasource.yaml` 等指向）
- xxl-job-admin（定时任务调度中心）

> **网络要点**：minikube docker driver 下，Pod 访问宿主机服务用 `host.minikube.internal`（minikube 已在 CoreDNS 内置该域名解析到宿主机，实测 Nacos 8848 / ES 9200 等均可达）。**不要用 `host.docker.internal`**——它是 Docker Desktop 给宿主机上容器用的别名，CoreDNS 里没有对应条目，Pod 里解析不稳定。下文所有 YAML 已统一用 `host.minikube.internal`，如需换环境再按实际替换。

### 2.3 构建工具

- JDK 17
- Maven 3.9+
- minikube（建议 v1.31+，以支持 `minikube image build`）

---

## 3. 代码构建

在项目根目录执行：

```powershell
mvn clean package -DskipTests
```

产物（各模块 `target/` 下生成 fat jar）：

| 模块 | 产物 |
|---|---|
| oj-judge-worker | `oj-judge-worker-1.0-SNAPSHOT.jar` |
| oj-gateway / oj-friend / oj-judge / oj-system / oj-job | 各自 `*-1.0-SNAPSHOT.jar` |

> 也可只构建判题 worker：`mvn -pl oj-judge-worker -am package -DskipTests`。

---

## 4. 镜像构建（containerd 运行时）

> **为什么不用 `docker-env`**：`eval $(minikube docker-env)` 是 bash 语法，且仅对 docker 运行时有效；在 containerd 运行时下它属于实验性功能，Windows 上还会触发 SSH agent 报错。改用 `minikube image build` 直接把镜像构建进 minikube 的 containerd，Pod 用 `imagePullPolicy: IfNotPresent` 即可直接拉到，无需推送镜像仓库。

### 4.1 构建方式速览

| 方式 | 命令 | 适用场景 |
|---|---|---|
| `minikube image build` | 直接由 minikube 构建并加载 | 推荐，无需本地 docker |
| `docker build` + `minikube image load` | 本地 docker 构建后加载进 minikube | 已有本地 docker 构建流程 |

### 4.2 judge-worker 镜像（含 JDK，能编译）

`oj-judge-worker/Dockerfile` 已提供（基于 `eclipse-temurin:17-jdk-alpine`，含 `javac/java`，并以非 root 用户运行）：

```powershell
cd oj-judge-worker
minikube image build -t judge-worker:1.0.0 .
cd ..
```

### 4.3 平台微服务镜像（JRE 即可）

> ⚠️ **当前仅有 `oj-judge-worker/Dockerfile`，其余 5 个平台微服务的 Dockerfile 尚未创建**，需先在各模块目录下新建。

每个微服务使用如下通用 Dockerfile（**JRE 即可**，平台服务不参与编译；`-Dfile.encoding=UTF-8` 用于避免 Nacos 中文配置解析失败）：

```dockerfile
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/<模块>-1.0-SNAPSHOT.jar app.jar
ENTRYPOINT ["java", "-Dfile.encoding=UTF-8", "-jar", "app.jar"]
```

例如 `oj-gateway/Dockerfile`：

```dockerfile
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/oj-gateway-1.0-SNAPSHOT.jar app.jar
ENTRYPOINT ["java", "-Dfile.encoding=UTF-8", "-jar", "app.jar"]
```

`oj-modules` 下各子模块（oj-friend / oj-judge / oj-system / oj-job）的 Dockerfile 内容同理，只需把 `COPY target/<模块>-1.0-SNAPSHOT.jar` 换成对应模块名。

分别构建（在项目根目录执行）：

```powershell
minikube image build -t oj-gateway:1.0.0 -f Dockerfile oj-gateway
minikube image build -t oj-friend:1.0.0 -f Dockerfile oj-modules/oj-friend
minikube image build -t oj-judge:1.0.0 -f Dockerfile oj-modules/oj-judge
minikube image build -t oj-system:1.0.0 -f Dockerfile oj-modules/oj-system
minikube image build -t oj-job:1.0.0 -f Dockerfile oj-modules/oj-job
```

> 说明：`-f` 指定 Dockerfile 路径（**相对构建上下文目录，不是当前目录**），最后一个参数是构建上下文目录（各模块目录，`COPY target/...` 会从该目录下的 `target/` 取 jar）。因此当上下文是各模块目录时，`-f` 只写 `Dockerfile` 即可；若写成 `-f oj-gateway/Dockerfile` 会静默失败（非 verbose 下无输出，可用 `--alsologtostderr -v=3` 排查）。

### 4.4 备选：本地 docker 构建后加载

如果你习惯本地 docker 构建，可先 `docker build`，再 `minikube image load` 加载进 minikube：

```powershell
docker build -t judge-worker:1.0.0 .
minikube image load judge-worker:1.0.0
```

### 4.5 验证镜像已就绪

```powershell
minikube image ls
```

确认列表中包含 `judge-worker:1.0.0`、`oj-gateway:1.0.0` 等标签。

---

## 5. 部署到 K8s

清单位于 `deploy/k8s/`，按顺序应用（在项目根目录执行）：

```powershell
# 1. 命名空间
kubectl apply -f deploy/k8s/00-namespaces.yaml

# 2. 判题 Pod 池（兜底）
kubectl apply -f deploy/k8s/01-judge-worker-deployment.yaml

# 3. 平台微服务（Deployment + ClusterIP Service + readinessProbe）
kubectl apply -f deploy/k8s/04-platform-deployments.yaml

# 4. 网关对外暴露
kubectl apply -f deploy/k8s/05-gateway-service.yaml
```

> `04-platform-deployments.yaml` 现在同时包含：5 个平台微服务的 Deployment（带 readinessProbe）、以及 `oj-system`(9201)/`oj-friend`(9204) 两个 **ClusterIP Service**。网关路由走 `http://oj-system:9201` / `http://oj-friend:9204` 的集群 DNS 转发，服务发现不再依赖 Nacos 注册中心。

查看状态：

```powershell
kubectl get pods -n oj-judge-exec
kubectl get pods -n oj-platform
```

> - 部署前请确认各 YAML 中的 `RABBITMQ_HOST`、`NACOS_SERVER` 等地址已改为你的实际外部中间件地址。
> - 如果 Pod 卡在 `Pending` / `ImagePullBackOff`，通常是镜像还没构建进 minikube。补齐第 4 节镜像后，强制重建让 Pod 重新拉取：

```powershell
kubectl rollout restart deployment -n oj-judge-exec judge-worker
kubectl rollout restart deployment -n oj-platform
```

---

## 6. 弹性扩容（KEDA，可选）

「Pod 池兜底 + 高峰扩 Job」依赖 KEDA 基于 RabbitMQ 队列深度自动创建临时 Job。

### 6.1 安装 KEDA

```powershell
helm repo add kedacore https://kedacore.github.io/charts
helm repo update
helm install keda kedacore/keda --namespace keda --create-namespace
```

### 6.2 应用 ScaledJob

```powershell
kubectl apply -f deploy/k8s/03-judge-worker-scaledjob.yaml
```

当 `oj.judge.queue` 队列长度超过 `10` 时，KEDA 自动拉起 judge-worker Job；Job 处理完自动退出，`ttlSecondsAfterFinished` 到期后清理。

> 未安装 KEDA 时，也可手动补位：`kubectl apply -f deploy/k8s/02-judge-worker-job.yaml`（一次性 Job）。

---

## 7. 验证

### 7.1 基础检查

```powershell
# 判题 worker 就绪
kubectl get deploy judge-worker -n oj-judge-exec

# 平台微服务就绪
kubectl get pods -n oj-platform
```

### 7.2 判题链路验证

1. 通过网关提交代码（`oj-gateway` NodePort `30080` → `oj-friend` 提交接口）。
2. 观察判题队列被消费：

```powershell
kubectl logs -n oj-judge-exec -l app=judge-worker --tail=50
```

3. 确认结果落库：查询 MySQL 中 `tb_user_submit.status` 由 `2`（pending）变为 `0/1`，`tb_judge_mq_consume_log.consume_status` 变为 `1`。

### 7.3 高峰扩 Job 验证

向判题队列灌入大量任务，观察：

```powershell
kubectl get jobs -n oj-judge-exec -w
```

---

## 8. 关键配置说明

### 8.1 判题隔离与资源限制

- 每个 judge-worker Pod 是独立隔离单元（namespace + cgroup），并通过 `securityContext` 关闭特权、丢弃 capabilities、启用 `RuntimeDefault` seccomp。
- Pod 级 `resources.limits`（默认 `1C/512Mi`）防止恶意提交拖垮节点；`JudgeExecutor` 内还通过 `-Xmx` 与 `waitFor` 超时做第一层限制。
- 需要更强隔离时，可在 minikube 启用 gVisor/Kata 运行时，为 `oj-judge-exec` 指定 RuntimeClass。

### 8.2 环境变量速查

| 变量 | 作用 | 默认 |
|---|---|---|
| `JUDGE_WORKER_MODE` | `consumer`=常驻 / `job`=一次性 | `consumer` |
| `JUDGE_JOB_MAX_TASKS` | Job 形态最多处理条数 | `1` |
| `JUDGE_JOB_IDLE_TIMEOUT_MS` | Job 拉取空队列等待超时 | `5000` |
| `RABBITMQ_HOST` / `PORT` / `USERNAME` / `PASSWORD` / `VHOST` | 外部 RabbitMQ | `localhost` 系列 |
| `NACOS_SERVER` | 外部 Nacos | `localhost:8848` |

### 8.3 常见问题

- **Pod 连不上宿主机中间件**：确认地址用的是 `host.minikube.internal`（而非 `host.docker.internal`）；仍不通时改为宿主机局域网 IP，或确认中间件监听在 `0.0.0.0`。
- **judge-worker 编译报错**：确认镜像是 `*-jdk-*`（含 javac），而非 JRE。
- **平台服务启动报中文/JSON 解析异常**：确认 Dockerfile `ENTRYPOINT` 已加 `-Dfile.encoding=UTF-8`（Nacos 中文配置解析依赖 UTF-8）。
- **结果队列堆积**：检查 `oj-judge` 结果消费者是否运行、Nacos 中 `common-datasource.yaml` 数据源是否可达。
- **判题任务长时间 pending**：Job 形态采用 `receive` 自动 ack，worker 崩溃可能导致该条丢失；可配合 xxl-job 定时扫描超时 pending 的提交兜底。
- **`minikube image build` 提示命令不存在**：minikube 版本过旧，升级到 v1.31+，或改用第 4.4 节 `docker build` + `minikube image load` 方案。
