# 红色故事沉浸式答题闯关平台 — Docker 部署交付说明

本交付包适用于 **Ubuntu 24.04（或其他支持 Docker Compose v2 的 Linux 服务器）** 一键容器化部署。后端镜像 `red-story-backend:1.0.0` 已预先构建完成，无需在目标服务器重新编译代码或运行 `Dockerfile`。

---
（TLS未配置，请在重新配置时注意）
## 一、交付文件清单

| 文件 / 目录                    | 说明                                       | 备注                                      |
| :------------------------- | :--------------------------------------- | :-------------------------------------- |
| `red-story-backend.tar.gz` | 后端 Spring Boot Docker 镜像导出包              | 对应镜像名 `red-story-backend:1.0.0`         |
| `docker-compose.yml`       | 四服务编排配置（MySQL + Redis + Backend + Nginx） | 固定使用桥接网络 `red-story-net`                |
| `nginx.conf`               | Nginx 反向代理与 Vue SPA 静态托管配置               | 代理 `/api/` 至 `backend:8080`             |
| `index.html`、`assets/` 与 `sdk/` | 前端 Vue 3 构建产物目录（含图形验证码 `ct4.js`） | 需把 `frontend/dist/` **内部全部文件**放入 `nginx/html/` |
| `redistoriesdata.sql`      | MySQL 干净基线数据库导出文件                        | 含 17 张表结构、5 时期、15 信物、20 剧本、153 节点、72 素材 |
| `.env.prod`                | 生产环境配置（数据库、Redis、JWT、OSS、短信与图形认证凭据） | 需核对密码与密钥，权限建议设为 `600`                     |

---

## 二、目标服务器目录结构规范

请严格按以下路径摆放文件（与 `docker-compose.yml` 挂载路径一一对应）：

### 1. 环境变量文件（敏感配置隔离存放）

```text
/etc/red-story-platform/
└── .env.prod
```

### 2. 主部署目录（示例：`/usr/local/red-story-web/`）

```text
/usr/local/red-story-web/
├── docker-compose.yml                 # 编排文件
├── redistoriesdata.sql        # 必须与 docker-compose.yml 同级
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
sudo mkdir -p /usr/local/red-story-web/nginx/conf
sudo mkdir -p /usr/local/red-story-web/nginx/html
sudo mkdir -p /usr/local/red-story-web/redis/data
```

1. 将 `.env.prod` 放入 `/etc/red-story-platform/.env.prod`，并收紧权限、确保为 LF 换行：
   ```bash
   sudo sed -i 's/\r$//' /etc/red-story-platform/.env.prod
   sudo chmod 600 /etc/red-story-platform/.env.prod
   ```
2. 将 `docker-compose.yml`、`redistoriesdata.sql` 放入 `/usr/local/red-story-web/`。
3. 将 `nginx.conf` 放入 `/usr/local/red-story-web/nginx/conf/nginx.conf`。
4. 将前端 `frontend/dist/` 下的全部文件（`index.html`、`assets/`、`sdk/`）直接复制到 `/usr/local/red-story-web/nginx/html/`。

> **注意**：请确保 `/usr/local/red-story-web/mysql` 目录在首次启动前不存在或为空目录，否则 MySQL 容器会跳过 `redistoriesdata.sql` 的自动初始化导入。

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
SMS_SCHEME_NAME=<号码认证方案名称（可选）>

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

### 3. 导入后端 Docker 镜像(根据具体文件来搞)

在 `red-story-backend_1.0.0.tar` 所在目录执行：

```bash
docker load -i red-story-backend_1.0.0.tar
docker images | grep red-story-backend
```

### 4. 启动全部容器服务

```bash
cd /usr/local/red-story-web
docker compose --env-file /etc/red-story-platform/.env.prod up -d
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
docker compose down
```
