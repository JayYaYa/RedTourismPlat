# 红色故事沉浸式答题闯关平台 — Docker 部署交付说明

本交付包适用于 **Ubuntu 24.04（或其他支持 Docker Compose v2 的 Linux 服务器）** 一键容器化部署。后端镜像 `red-story-backend:2.0` 已预先构建完成，无需在目标服务器重新编译代码或运行 `Dockerfile`。

---
（TLS未配置，请在重新配置时注意）
## 一、交付文件清单

| 文件 / 目录                         | 说明                                       | 备注                                      |
| :------------------------------ | :--------------------------------------- | :-------------------------------------- |
| `red-story-backend-2.0.tar.gz`  | 后端 Spring Boot Docker 镜像导出包              | 对应镜像名 `red-story-backend:2.0`           |
| `docker-compose.yml`            | 四服务编排配置（MySQL + Redis + Backend + Nginx） | 固定使用桥接网络 `red-story-net`                |
| `nginx.conf`                    | Nginx 反向代理与 Vue SPA 静态托管配置               | 代理 `/api/` 至 `backend:8080`             |
| `index.html`、`assets/` 与 `sdk/` | 前端 Vue 3 构建产物目录（含图形验证码 `ct4.js`）         | 需把 `dist/` **内部全部文件**放入 `nginx/html/`   |
| `redstoriesdata.sql`            | MySQL 干净基线数据库导出文件                        | 含 17 张表结构、5 时期、15 信物、20 剧本、153 节点、72 素材 |
| `.env.prod`                     | 生产环境配置（数据库、Redis、JWT、OSS、短信与图形认证凭据）      | 需核对密码与密钥，权限建议设为 `600`                   |

---

## 二、目标服务器目录结构规范

请严格按以下路径摆放文件（与 `docker-compose.yml` 挂载路径一一对应）：

### 1. 环境变量文件（敏感配置隔离存放）

```text
/etc/red-story-platform/
└── .env.prod
```

### 2. 主部署目录（`/opt/red-story-web/`）

```text
/opt/red-story-web/
├── docker-compose.yml                 # 编排文件
├── redstoriesdata.sql                 # 必须与 docker-compose.yml 同级
├── mysql/                             # MySQL 数据持久化目录（首次启动前必须为空或不存在）
├── redis/
│   └── data/                          # Redis AOF 持久化目录
└── nginx/
    ├── conf/
    │   └── nginx.conf                 # 站点配置文件（不可缺少 conf/ 子目录）
    └── html/                          # 将 frontend/dist/ 里面的内容直接放进此处
        ├── index.html
        ├── assets/
        └── sdk/
            └── ct4.js                 # 图形滑块验证码前端 SDK
```

---

## 三、部署步骤

### 1. 创建目录并摆放文件

```bash
sudo mkdir -p /etc/red-story-platform
sudo mkdir -p /opt/red-story-web/nginx/conf
sudo mkdir -p /opt/red-story-web/nginx/html
sudo mkdir -p /opt/red-story-web/redis/data
```

1. 将 `.env.prod` 放入 `/etc/red-story-platform/.env.prod`，并收紧权限、确保为 LF 换行：
   ```bash
   sudo sed -i 's/\r$//' /etc/red-story-platform/.env.prod
   sudo chmod 600 /etc/red-story-platform/.env.prod
   ```
2. 将 `docker-compose.yml`、`redstoriesdata.sql` 放入 `/opt/red-story-web/`。
3. 将 `nginx.conf` 放入 `/opt/red-story-web/nginx/conf/nginx.conf`（部署前请确认 `server_name` 与目标服务器 IP 或域名一致）。
4. 将前端 `dist/` 下的全部文件（`index.html`、`assets/`、`sdk/`）直接复制到 `/opt/red-story-web/nginx/html/`。

> **注意**：请确保 `/opt/red-story-web/mysql` 目录在首次启动前不存在或为空目录，否则 MySQL 容器会跳过 `redstoriesdata.sql` 的自动初始化导入。

### 2. 核对 `.env.prod` 关键配置

在 `/etc/red-story-platform/.env.prod` 中确认以下字段（Docker 内网直接通过服务名通信）：

```env
DB_URL=jdbc:mysql://mysql:3306/redstoriesdata?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
DB_USERNAME=root
DB_PASSWORD=<生产MySQL密码>

REDIS_HOST=redis
REDIS_PORT=6379
REDIS_PASSWORD=<生产Redis密码>
REDIS_DATABASE=0

JWT_SECRET=<至少32位强随机字符串>
SERVER_PORT=8080

# 阿里云号码认证短信配置（生产环境务必关闭 Mock）
SMS_MOCK_ENABLED=false
SMS_ENDPOINT=dypnsapi.aliyuncs.com
SMS_ACCESS_KEY_ID=<阿里云SMS_AccessKeyId（留空则复用OSS_ACCESS_KEY_ID）>
SMS_ACCESS_KEY_SECRET=<阿里云SMS_AccessKeySecret（留空则复用OSS_ACCESS_KEY_SECRET）>
SMS_SIGN_NAME=<短信签名名称>
SMS_TEMPLATE_CODE=<短信模板编码>

# 阿里云图形滑块验证码配置（生产环境开启）
CAPTCHA_ENABLED=true
CAPTCHA_MOCK_ENABLED=false
CAPTCHA_SCHEME_CODE=FG000000009809790007
CAPTCHA_APP_ID=<图形认证AppId>
CAPTCHA_APP_KEY=<图形认证AppKey（仅服务端HMAC验签，严禁下发前端）>
CAPTCHA_VALIDATE_URL=https://captcha.alicaptcha.com/validate
CAPTCHA_SDK_URL=/sdk/ct4.js
```

- 阿里云 OSS 配置（`OSS_ENDPOINT`、`OSS_BUCKET`、`OSS_ACCESS_KEY_ID`、`OSS_ACCESS_KEY_SECRET`、`OSS_DOMAIN`）保持不变即可直接复用云端已上传的 72 张视觉素材。
- 若通过 Nginx 同源访问（无独立前后端跨域端口），可删除 `CORS_ALLOWED_ORIGINS` 配置行；若绑定域名或独立端口跨域访问，请填写实际前端地址（如 `https://your-domain.com`）。
- 如需与阿里云图形验证码服务商确认出站放行，后端容器需可访问 `https://captcha.alicaptcha.com/validate` 与 `dypnsapi.aliyuncs.com`。

### 3. 核对 `nginx.conf` 关键配置（本配置为配置https,配置时需注意）

在 `/opt/red-story-web/nginx/conf/nginx.conf` 中确认以下配置项：

- **`server_name`**：当前配置为 `192.168.88.133`，部署至其他服务器或绑定域名时请修改为实际 IP 或域名（若不限定主机名可填 `_`）。
- **`client_max_body_size`**：设为 `20M`，与后端 `spring.servlet.multipart.max-request-size=20MB` 对齐，确保素材/头像上传不被拦截。
- **静态资源与 SPA 路由**：`root /usr/share/nginx/html;` 搭配 `try_files $uri $uri/ /index.html;`，保障 H5 端与 `/admin/**` 刷新不报 404；`/assets/` 缓存 `30d`，图形验证码 SDK `/sdk/` 缓存 `7d`。
- **API 反向代理**：`location /api/` 转发至 `http://backend:8080`（末尾不加斜杠，保留 `/api` 前缀），并透传 `Host`、`X-Real-IP`、`X-Forwarded-For`、`X-Forwarded-Proto`。
- **HTTPS / TLS（可选）**：当前尚未启用 TLS。如需开启 HTTPS，请在 `docker-compose.yml` 中放开 `443:443` 端口与 `./ssl:/etc/nginx/ssl:ro` 挂载注释，并在 `nginx.conf` 中补充 `listen 443 ssl;` 及证书配置，修改后执行 `docker compose up -d --force-recreate nginx` 生效。

### 4. 核对 `docker-compose.yml` 关键配置（如果配置https，注意修改该配置）

在 `/opt/red-story-web/docker-compose.yml` 中确认以下编排配置（与上述目录结构一一对应）：

- **四服务与镜像**：
  - `mysql`（`mysql:8.0.44`，容器名 `red-story-mysql`）：字符集 `utf8mb4` / `utf8mb4_unicode_ci`，时区 `Asia/Shanghai`。
  - `redis`（`redis:8.0-alpine`，容器名 `red-story-redis`）：开启 AOF 持久化（`--appendonly yes`）与密码认证，时区 `Asia/Shanghai`。
  - `backend`（`red-story-backend:2.0`，容器名 `red-story-backend`）：通过 `env_file` 加载 `/etc/red-story-platform/.env.prod`。
  - `nginx`（`nginx:1.27-alpine`，容器名 `red-story-nginx`）：默认映射 `80:80`；如需 HTTPS 可取消 `443:443` 与 `./ssl:/etc/nginx/ssl:ro` 注释。
- **关键卷挂载**：
  - MySQL 数据目录：`/opt/red-story-web/mysql:/var/lib/mysql`
  - 初始化 SQL：`./redstoriesdata.sql:/docker-entrypoint-initdb.d/01_redstoriesdata.sql:ro`（仅数据目录为空时自动执行）
  - Redis 数据目录：`/opt/red-story-web/redis/data:/data`
  - 前端静态产物：`/opt/red-story-web/nginx/html:/usr/share/nginx/html:ro`
  - Nginx 配置：`/opt/red-story-web/nginx/conf/nginx.conf:/etc/nginx/conf.d/default.conf:ro`
- **网络与启动顺序**：四服务均加入桥接网络 `red-story-net`；`backend` 依赖 `mysql` 与 `redis` 健康检查通过（`service_healthy`）后再启动；`nginx` 依赖 `backend`。
- **环境变量注入**：启动时须附带 `--env-file /etc/red-story-platform/.env.prod`，用于替换 `DB_PASSWORD` 与 `REDIS_PASSWORD` 占位符。

### 5. 导入后端 Docker 镜像（根据具体导出文件名调整）

在 `red-story-backend_2.0.tar` 所在目录执行：

```bash
docker load -i red-story-backend-2.0.tar.gz
docker images | grep red-story-backend
```

### 6. 启动与关闭全部容器服务

```bash
cd /opt/red-story-web

# 启动全部服务
docker compose --env-file /etc/red-story-platform/.env.prod up -d

# 仅暂停全部容器（保留容器与网络，后续可直接 start 恢复）
docker compose --env-file /etc/red-story-platform/.env.prod stop

# 关闭并移除全部容器与网络（数据保留在宿主机挂载目录）
docker compose --env-file /etc/red-story-platform/.env.prod down
```

---

## 四、启动后验收与日常运维命令

### 1. 检查运行状态与健康检查

```bash
# 查看 4 个容器是否均为 Up / healthy
docker compose ps

# 探测后端存活接口
curl -fsS http://127.0.0.1/api/health
```

### 2. 浏览器访问验收

- **H5 学习端**：`http://<服务器IP>`
- **PC 管理端**：`http://<服务器IP>/admin`
- 建议登录后第一时间修改默认管理员 `admin` 密码为生产强密码，并在管理端 `/admin/dashboard` 确认星火规则配置。

### 3. 常用运维命令

```bash
# 查看实时日志
docker compose logs -f backend
docker compose logs -f mysql

# 修改了 .env.prod 或 nginx.conf 后重启生效
docker compose --env-file /etc/red-story-platform/.env.prod up -d --force-recreate

# 停止全部服务（数据保留在宿主机挂载目录）
docker compose --env-file /etc/red-story-platform/.env.prod down
```
