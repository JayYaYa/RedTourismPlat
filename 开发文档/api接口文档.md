# 红色故事沉浸式答题闯关平台 API 接口文档

> 基础路径：`/api`（开发环境 `http://localhost:8080/api`）
>
> 通用请求头：注册用户/管理员携带 `Authorization: Bearer <accessToken>`；游客携带 `X-Guest-Token: <uuid-v4>`；幂等写接口携带 `X-Request-Id: <uuid-v4>`。

## 1. 认证、游客与用户管理

### 1.1 创建或刷新游客会话

#### 1.1.1 基本信息

> 请求路径：/api/guest/session
>
> 请求方式：POST
>
> 接口描述：校验或创建 7 天有效期的游客会话，返回游客雪花 ID 与过期时间

#### 1.1.2 请求参数

格式：请求头参数

参数说明：

| 参数名        | 类型   | 是否必须 | 备注                           |
| ------------- | ------ | -------- | ------------------------------ |
| X-Guest-Token | string | 必须     | 前端生成的 UUID v4 游客凭证    |

请求参数样例：

```text
Header: X-Guest-Token: 550e8400-e29b-41d4-a716-446655440000
```

#### 1.1.3 响应数据

参数格式：application/json

参数说明：

| 参数名       | 类型   | 是否必须 | 备注                              |
| ------------ | ------ | -------- | --------------------------------- |
| code         | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message      | string | 必须     | 提示信息                          |
| data         | object | 非必须   | 返回的数据                        |
| \|- guestId  | string | 非必须   | 游客雪花 ID                       |
| \|- expiresAt| string | 非必须   | 会话过期时间（ISO-8601）          |
| timestamp    | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "guestId": "900001",
    "expiresAt": "2026-12-22T19:30:00+08:00"
  },
  "timestamp": 1734262200000
}
```

---

### 1.2 用户注册

#### 1.2.1 基本信息

> 请求路径：/api/auth/register
>
> 请求方式：POST
>
> 接口描述：用户使用账号、密码及短信验证码注册账号并绑定唯一手机号（需携带 `X-Request-Id`）

#### 1.2.2 请求参数

格式：application/json

参数说明：

| 参数名   | 类型   | 是否必须 | 备注                               |
| -------- | ------ | -------- | ---------------------------------- |
| username | string | 必须     | 登录账号（3~32 位，全局唯一）      |
| password | string | 必须     | 密码（8~20 位且同时包含字母与数字）|
| nickname | string | 非必须   | 昵称（≤ 12 字符，默认同用户名）    |
| phone    | string | 必须     | 11 位中国大陆手机号（一机一号）    |
| code     | string | 必须     | 6 位短信验证码                     |

请求参数样例：

```json
{
  "username": "learner01",
  "password": "abc12345",
  "nickname": "星火少年",
  "phone": "13800138000",
  "code": "123456"
}
```

#### 1.2.3 响应数据

参数格式：application/json

参数说明：

| 参数名             | 类型   | 是否必须 | 备注                              |
| ------------------ | ------ | -------- | --------------------------------- |
| code               | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message            | string | 必须     | 提示信息                          |
| data               | object | 非必须   | 返回的数据                        |
| \|- tokens         | object | 非必须   | 双令牌对象                        |
| \|- \|- accessToken| string | 非必须   | 访问令牌（有效期 1800s）          |
| \|- \|- refreshToken| string| 非必须   | 刷新令牌（有效期 7 天）           |
| \|- \|- tokenType  | string | 非必须   | 固定为 `Bearer`                   |
| \|- \|- expiresIn  | number | 非必须   | 过期秒数                          |
| \|- user           | object | 非必须   | 个人档案（UserProfileVO）         |
| timestamp          | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "tokens": {
      "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
      "refreshToken": "rt_9f8e7d6c...",
      "tokenType": "Bearer",
      "expiresIn": 1800
    },
    "user": {
      "userId": "10001",
      "username": "learner01",
      "nickname": "星火少年",
      "role": "ROLE_USER",
      "totalSpark": 0
    }
  },
  "timestamp": 1734262200000
}
```

---

### 1.3 账号密码登录

#### 1.3.1 基本信息

> 请求路径：/api/auth/login
>
> 请求方式：POST
>
> 接口描述：通过用户名与密码登录，连续 5 次失败锁定 15 分钟

#### 1.3.2 请求参数

格式：application/json

参数说明：

| 参数名   | 类型   | 是否必须 | 备注     |
| -------- | ------ | -------- | -------- |
| username | string | 必须     | 登录账号 |
| password | string | 必须     | 登录密码 |

请求参数样例：

```json
{
  "username": "learner01",
  "password": "abc12345"
}
```

#### 1.3.3 响应数据

参数格式：application/json

参数说明：

| 参数名     | 类型   | 是否必须 | 备注                              |
| ---------- | ------ | -------- | --------------------------------- |
| code       | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message    | string | 必须     | 提示信息                          |
| data       | object | 非必须   | 返回的数据（同 1.2.3）            |
| \|- tokens | object | 非必须   | 双令牌对象                        |
| \|- user   | object | 非必须   | 个人档案（UserProfileVO）         |
| timestamp  | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "tokens": {
      "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
      "refreshToken": "rt_9f8e7d6c...",
      "tokenType": "Bearer",
      "expiresIn": 1800
    },
    "user": {
      "userId": "10001",
      "username": "learner01",
      "nickname": "星火少年",
      "role": "ROLE_USER",
      "totalSpark": 120
    }
  },
  "timestamp": 1734262200000
}
```

---

### 1.4 获取图形认证公开配置

#### 1.4.1 基本信息

> 请求路径：/api/auth/captcha/config
>
> 请求方式：GET
>
> 接口描述：下发阿里云 H5 图形滑块认证所需公开参数（严禁下发 `appKey`）

#### 1.4.2 请求参数

无

#### 1.4.3 响应数据

参数格式：application/json

参数说明：

| 参数名         | 类型    | 是否必须 | 备注                              |
| -------------- | ------- | -------- | --------------------------------- |
| code           | number  | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message        | string  | 必须     | 提示信息                          |
| data           | object  | 非必须   | 返回的数据                        |
| \|- enabled    | boolean | 非必须   | 是否开启图形认证                  |
| \|- mockEnabled| boolean | 非必须   | 是否开启本地 Mock                 |
| \|- schemeCode | string  | 非必须   | 阿里云验证方案编码                |
| \|- appId      | string  | 非必须   | 图形认证 AppId                    |
| \|- sdkUrl     | string  | 非必须   | 前端 SDK 地址                     |
| timestamp      | number  | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "enabled": true,
    "mockEnabled": false,
    "schemeCode": "FG000000009809790007",
    "appId": "d4e5f6...",
    "sdkUrl": "/sdk/ct4.js"
  },
  "timestamp": 1734262200000
}
```

---

### 1.5 发送短信验证码

#### 1.5.1 基本信息

> 请求路径：/api/auth/sms/send
>
> 请求方式：POST
>
> 接口描述：完成图形滑块二次验签后发送阿里云号码认证短信验证码（60s 冷却，单号每日上限 10 次）

#### 1.5.2 请求参数

格式：application/json

参数说明：

| 参数名        | 类型   | 是否必须 | 备注                               |
| ------------- | ------ | -------- | ---------------------------------- |
| phone         | string | 必须     | 11 位中国大陆手机号                |
| lotNumber     | string | 非必须   | 图形认证流水号（启用图形认证必填） |
| captchaOutput | string | 非必须   | 图形认证输出参数                   |
| passToken     | string | 非必须   | 图形认证通过凭证                   |
| genTime       | string | 非必须   | 图形认证生成时间戳                 |

请求参数样例：

```json
{
  "phone": "13800138000",
  "lotNumber": "lot_123456",
  "captchaOutput": "out_xxx",
  "passToken": "pass_xxx",
  "genTime": "1734262200"
}
```

#### 1.5.3 响应数据

参数格式：application/json

参数说明：

| 参数名             | 类型   | 是否必须 | 备注                              |
| ------------------ | ------ | -------- | --------------------------------- |
| code               | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message            | string | 必须     | 提示信息                          |
| data               | object | 非必须   | 返回的数据                        |
| \|- cooldownSeconds| number | 非必须   | 重发冷却秒数（默认 60）           |
| \|- expireSeconds  | number | 非必须   | 验证码有效秒数（默认 300）        |
| timestamp          | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "cooldownSeconds": 60,
    "expireSeconds": 300
  },
  "timestamp": 1734262200000
}
```

---

### 1.6 短信验证码登录

#### 1.6.1 基本信息

> 请求路径：/api/auth/sms/login
>
> 请求方式：POST
>
> 接口描述：已绑定手机号的普通用户免密登录（管理员账号禁止短信登录）

#### 1.6.2 请求参数

格式：application/json

参数说明：

| 参数名 | 类型   | 是否必须 | 备注               |
| ------ | ------ | -------- | ------------------ |
| phone  | string | 必须     | 已绑定手机号       |
| code   | string | 必须     | 6 位短信验证码     |

请求参数样例：

```json
{
  "phone": "13800138000",
  "code": "123456"
}
```

#### 1.6.3 响应数据

参数格式：application/json

参数说明：

| 参数名     | 类型   | 是否必须 | 备注                              |
| ---------- | ------ | -------- | --------------------------------- |
| code       | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message    | string | 必须     | 提示信息                          |
| data       | object | 非必须   | 双令牌与个人档案（同 1.3.3）      |
| timestamp  | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "tokens": {
      "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
      "refreshToken": "rt_9f8e7d6c...",
      "tokenType": "Bearer",
      "expiresIn": 1800
    },
    "user": {
      "userId": "10001",
      "username": "learner01",
      "nickname": "星火少年",
      "phone": "138****8000",
      "role": "ROLE_USER"
    }
  },
  "timestamp": 1734262200000
}
```

---

### 1.7 短信重置密码

#### 1.7.1 基本信息

> 请求路径：/api/auth/password/reset
>
> 请求方式：POST
>
> 接口描述：未登录状态下通过已绑定手机号的短信验证码重置密码，并吊销全部令牌

#### 1.7.2 请求参数

格式：application/json

参数说明：

| 参数名      | 类型   | 是否必须 | 备注                                |
| ----------- | ------ | -------- | ----------------------------------- |
| phone       | string | 必须     | 已绑定手机号                        |
| code        | string | 必须     | 6 位短信验证码                      |
| newPassword | string | 必须     | 新密码（8~20 位同时包含字母和数字） |

请求参数样例：

```json
{
  "phone": "13800138000",
  "code": "123456",
  "newPassword": "newPass123"
}
```

#### 1.7.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | null                              |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": null,
  "timestamp": 1734262200000
}
```

---

### 1.8 刷新访问令牌

#### 1.8.1 基本信息

> 请求路径：/api/auth/refresh
>
> 请求方式：POST
>
> 接口描述：使用 Refresh Token 单次轮换刷新双令牌（旧 Refresh Token 立即失效）

#### 1.8.2 请求参数

格式：application/json

参数说明：

| 参数名       | 类型   | 是否必须 | 备注         |
| ------------ | ------ | -------- | ------------ |
| refreshToken | string | 必须     | 刷新令牌     |

请求参数样例：

```json
{
  "refreshToken": "rt_9f8e7d6c..."
}
```

#### 1.8.3 响应数据

参数格式：application/json

参数说明：

| 参数名              | 类型   | 是否必须 | 备注                              |
| ------------------- | ------ | -------- | --------------------------------- |
| code                | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message             | string | 必须     | 提示信息                          |
| data                | object | 非必须   | 新双令牌对象                      |
| \|- accessToken     | string | 非必须   | 新访问令牌                        |
| \|- refreshToken    | string | 非必须   | 新刷新令牌                        |
| \|- tokenType       | string | 非必须   | `Bearer`                          |
| \|- expiresIn       | number | 非必须   | 过期秒数                          |
| timestamp           | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
    "refreshToken": "rt_new1234...",
    "tokenType": "Bearer",
    "expiresIn": 1800
  },
  "timestamp": 1734262200000
}
```

---

### 1.9 退出登录

#### 1.9.1 基本信息

> 请求路径：/api/auth/logout
>
> 请求方式：POST
>
> 接口描述：清除用户全部 Refresh Token 并递增令牌版本号立即吊销历史 Access Token

#### 1.9.2 请求参数

无

#### 1.9.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | null                              |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": null,
  "timestamp": 1734262200000
}
```

---

### 1.10 游客资产幂等合并

#### 1.10.1 基本信息

> 请求路径：/api/guest/merge
>
> 请求方式：POST
>
> 接口描述：在单事务内将游客断点、错题、成绩、信物与去重后的星火合并至当前登录账号（需 `X-Guest-Token` 与 `X-Request-Id`）

#### 1.10.2 请求参数

格式：请求头参数

参数说明：

| 参数名        | 类型   | 是否必须 | 备注                  |
| ------------- | ------ | -------- | --------------------- |
| Authorization | string | 必须     | `Bearer <accessToken>`|
| X-Guest-Token | string | 必须     | 游客凭证 UUID v4      |
| X-Request-Id  | string | 必须     | 幂等请求 ID           |

请求参数样例：

```text
Header: Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
Header: X-Guest-Token: 550e8400-e29b-41d4-a716-446655440000
Header: X-Request-Id: 7c9e6679-7425-40de-944b-e07fc1f90ae7
```

#### 1.10.3 响应数据

参数格式：application/json

参数说明：

| 参数名              | 类型    | 是否必须 | 备注                              |
| ------------------- | ------- | -------- | --------------------------------- |
| code                | number  | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message             | string  | 必须     | 提示信息                          |
| data                | object  | 非必须   | 合并统计结果                      |
| \|- merged          | boolean | 非必须   | 是否执行合并                      |
| \|- alreadyMerged   | boolean | 非必须   | 是否此前已合并（幂等重放）        |
| \|- scriptsMerged   | number  | 非必须   | 合并剧本数                        |
| \|- relicsMerged    | number  | 非必须   | 合并信物数                        |
| \|- sparkTransferred| number  | 非必须   | 去重后净转入星火值                |
| timestamp           | number  | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "merged": true,
    "alreadyMerged": false,
    "scriptsMerged": 1,
    "relicsMerged": 1,
    "sparkTransferred": 120
  },
  "timestamp": 1734262200000
}
```

---

### 1.11 获取当前用户档案

#### 1.11.1 基本信息

> 请求路径：/api/users/me
>
> 请求方式：GET
>
> 接口描述：获取当前登录用户的成长档案、称号进度与学习统计

#### 1.11.2 请求参数

无

#### 1.11.3 响应数据

参数格式：application/json

参数说明：

| 参数名                | 类型   | 是否必须 | 备注                              |
| --------------------- | ------ | -------- | --------------------------------- |
| code                  | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message               | string | 必须     | 提示信息                          |
| data                  | object | 非必须   | 用户档案（UserProfileVO）         |
| \|- userId            | string | 非必须   | 用户 ID                           |
| \|- username          | string | 非必须   | 登录账号                          |
| \|- nickname          | string | 非必须   | 昵称                              |
| \|- phone             | string | 非必须   | 脱敏手机号（未绑定为 null）       |
| \|- avatarUrl         | string | 非必须   | 头像 URL                          |
| \|- signature         | string | 非必须   | 个性签名                          |
| \|- role              | string | 非必须   | `ROLE_USER` / `ROLE_ADMIN`        |
| \|- title             | object | 非必须   | 当前称号 `{ titleId, titleName }` |
| \|- nextTitle         | object | 非必须   | 下一称号 `{ titleId, titleName, minSpark }` |
| \|- totalSpark        | number | 非必须   | 累计星火值                        |
| \|- clearRate         | number | 非必须   | 通关率（0~1）                     |
| \|- firstTryAccuracy  | number | 非必须   | 首次准确率（0~1）                 |
| \|- totalPlays        | number | 非必须   | 累计完成推演次数                  |
| \|- streakDays        | number | 非必须   | 连续学习天数                      |
| \|- unlockedRelicCount| number | 非必须   | 已解锁信物数                      |
| \|- relicTotal        | number | 非必须   | 启用信物总数                      |
| timestamp             | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "userId": "10001",
    "username": "learner01",
    "nickname": "星火少年",
    "phone": "138****8000",
    "avatarUrl": "https://oss.example.com/avatar/1.png",
    "signature": "重走长征路",
    "role": "ROLE_USER",
    "title": { "titleId": "1", "titleName": "星火初燃" },
    "nextTitle": { "titleId": "2", "titleName": "红色交通员", "minSpark": 200 },
    "totalSpark": 120,
    "clearRate": 0.1,
    "firstTryAccuracy": 0.85,
    "totalPlays": 2,
    "streakDays": 1,
    "unlockedRelicCount": 2,
    "relicTotal": 15
  },
  "timestamp": 1734262200000
}
```

---

### 1.12 修改个人资料

#### 1.12.1 基本信息

> 请求路径：/api/users/me
>
> 请求方式：PUT
>
> 接口描述：修改当前用户的昵称与个人签名（含 XSS 过滤）

#### 1.12.2 请求参数

格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注         |
| --------- | ------ | -------- | ------------ |
| nickname  | string | 非必须   | 昵称（≤ 12字）|
| signature | string | 非必须   | 签名（≤ 50字）|

请求参数样例：

```json
{
  "nickname": "新的昵称",
  "signature": "新的签名"
}
```

#### 1.12.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | 更新后的个人档案（同 1.11.3）     |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "userId": "10001",
    "nickname": "新的昵称",
    "signature": "新的签名"
  },
  "timestamp": 1734262200000
}
```

---

### 1.13 发送改密短信验证码

#### 1.13.1 基本信息

> 请求路径：/api/users/me/password/sms-send
>
> 请求方式：POST
>
> 接口描述：向当前登录用户已绑定手机号发送改密验证码（支持前置图形验签）

#### 1.13.2 请求参数

格式：application/json

参数说明：

| 参数名        | 类型   | 是否必须 | 备注             |
| ------------- | ------ | -------- | ---------------- |
| lotNumber     | string | 非必须   | 图形认证流水号   |
| captchaOutput | string | 非必须   | 图形认证输出参数 |
| passToken     | string | 非必须   | 图形认证通过凭证 |
| genTime       | string | 非必须   | 图形认证时间戳   |

请求参数样例：

```json
{
  "lotNumber": "lot_123456",
  "captchaOutput": "out_xxx",
  "passToken": "pass_xxx",
  "genTime": "1734262200"
}
```

#### 1.13.3 响应数据

参数格式：application/json

参数说明：

| 参数名             | 类型   | 是否必须 | 备注                              |
| ------------------ | ------ | -------- | --------------------------------- |
| code               | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message            | string | 必须     | 提示信息                          |
| data               | object | 非必须   | 冷却与过期时间（同 1.5.3）        |
| timestamp          | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "cooldownSeconds": 60,
    "expireSeconds": 300
  },
  "timestamp": 1734262200000
}
```

---

### 1.14 短信验证码修改密码

#### 1.14.1 基本信息

> 请求路径：/api/users/me/password
>
> 请求方式：PUT
>
> 接口描述：通过已绑定手机短信验证码修改密码并吊销全部令牌

#### 1.14.2 请求参数

格式：application/json

参数说明：

| 参数名      | 类型   | 是否必须 | 备注                                |
| ----------- | ------ | -------- | ----------------------------------- |
| code        | string | 必须     | 6 位短信验证码                      |
| newPassword | string | 必须     | 新密码（8~20 位同时包含字母和数字） |

请求参数样例：

```json
{
  "code": "123456",
  "newPassword": "def67890"
}
```

#### 1.14.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | null                              |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": null,
  "timestamp": 1734262200000
}
```

---

### 1.15 绑定或换绑手机号

#### 1.15.1 基本信息

> 请求路径：/api/users/me/phone
>
> 请求方式：PUT
>
> 接口描述：为当前登录用户绑定或换绑唯一手机号（一机一号校验，需携带 `X-Request-Id`）

#### 1.15.2 请求参数

格式：application/json

参数说明：

| 参数名 | 类型   | 是否必须 | 备注               |
| ------ | ------ | -------- | ------------------ |
| phone  | string | 必须     | 11 位中国大陆手机号|
| code   | string | 必须     | 6 位短信验证码     |

请求参数样例：

```json
{
  "phone": "13900139000",
  "code": "123456"
}
```

#### 1.15.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | 更新后的个人档案（同 1.11.3）     |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "userId": "10001",
    "phone": "139****9000"
  },
  "timestamp": 1734262200000
}
```

---

### 1.16 上传个人头像

#### 1.16.1 基本信息

> 请求路径：/api/users/me/avatar
>
> 请求方式：POST
>
> 接口描述：上传用户头像至阿里云 OSS（JPG/PNG/WebP，≤ 2MB）

#### 1.16.2 请求参数

格式：multipart/form-data

参数说明：

| 参数名 | 类型 | 是否必须 | 备注                  |
| ------ | ---- | -------- | --------------------- |
| file   | file | 必须     | 头像图片文件（≤ 2MB） |

请求参数样例：

```text
FormData: file=@avatar.png
```

#### 1.16.3 响应数据

参数格式：application/json

参数说明：

| 参数名       | 类型   | 是否必须 | 备注                              |
| ------------ | ------ | -------- | --------------------------------- |
| code         | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message      | string | 必须     | 提示信息                          |
| data         | object | 非必须   | 返回的数据                        |
| \|- avatarUrl| string | 非必须   | 头像 OSS 访问地址                 |
| timestamp    | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "avatarUrl": "https://oss.example.com/avatars/10001.png"
  },
  "timestamp": 1734262200000
}
```

---

## 2. 沙盘与互动闯关

### 2.1 获取时空沙盘大厅

#### 2.1.1 基本信息

> 请求路径：/api/play/sandbox
>
> 请求方式：GET
>
> 接口描述：获取历史时期、剧本解锁链及个人进度（注册用户或游客可用）

#### 2.1.2 请求参数

无

#### 2.1.3 响应数据

参数格式：application/json

参数说明：

| 参数名                        | 类型      | 是否必须 | 备注                              |
| ----------------------------- | --------- | -------- | --------------------------------- |
| code                          | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message                       | string    | 必须     | 提示信息                          |
| data                          | object    | 非必须   | 沙盘数据（SandboxVO）             |
| \|- chapters                  | object[ ] | 非必须   | 历史时期列表                      |
| \|- \|- chapterId             | string    | 非必须   | 时期 ID                           |
| \|- \|- chapterName           | string    | 非必须   | 时期名称                          |
| \|- \|- sortOrder             | number    | 非必须   | 排序序号                          |
| \|- \|- scripts               | object[ ] | 非必须   | 时期下剧本列表                    |
| \|- \|- \|- scriptId          | string    | 非必须   | 剧本 ID                           |
| \|- \|- \|- title             | string    | 非必须   | 剧本标题                          |
| \|- \|- \|- isFreeTrial       | boolean   | 非必须   | 是否游客免登录试玩                |
| \|- \|- \|- unlockState       | string    | 非必须   | `UNLOCKED` / `LOCKED_LOGIN_REQUIRED` / `LOCKED_PREVIOUS_SCRIPT` |
| \|- \|- \|- progress          | string    | 非必须   | `NOT_STARTED` / `IN_PROGRESS` / `CLEARED` |
| \|- \|- \|- bestScore         | number    | 非必须   | 历史最高分                        |
| timestamp                     | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "chapters": [
      {
        "chapterId": "1001",
        "chapterName": "星火燎原",
        "sortOrder": 1,
        "scripts": [
          {
            "scriptId": "2126670796733591553",
            "title": "八一枪声",
            "isFreeTrial": true,
            "unlockState": "UNLOCKED",
            "progress": "NOT_STARTED",
            "bestScore": 0
          }
        ]
      }
    ]
  },
  "timestamp": 1734262200000
}
```

---

### 2.2 获取角色身份卡

#### 2.2.1 基本信息

> 请求路径：/api/play/scripts/{scriptId}/briefing
>
> 请求方式：GET
>
> 接口描述：获取指定剧本开局前的角色简报、任务目标与奖励信物预览

#### 2.2.2 请求参数

格式：路径参数

参数说明：

| 参数名   | 类型   | 是否必须 | 备注    |
| -------- | ------ | -------- | ------- |
| scriptId | string | 必须     | 剧本 ID |

请求参数样例：

```text
/api/play/scripts/3001/briefing
```

#### 2.2.3 响应数据

参数格式：application/json

参数说明：

| 参数名               | 类型    | 是否必须 | 备注                              |
| -------------------- | ------- | -------- | --------------------------------- |
| code                 | number  | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message              | string  | 必须     | 提示信息                          |
| data                 | object  | 非必须   | 身份卡信息（BriefingVO）          |
| \|- scriptId         | string  | 非必须   | 剧本 ID                           |
| \|- title            | string  | 非必须   | 剧本标题                          |
| \|- eraBackground    | string  | 非必须   | 时代背景                          |
| \|- roleBriefing     | string  | 非必须   | 角色简介                          |
| \|- taskGoal         | string  | 非必须   | 任务目标                          |
| \|- initMorale       | number  | 非必须   | 初始士气值                        |
| \|- rewardRelic      | object  | 非必须   | 通关奖励信物 `{ relicId, relicName }` |
| timestamp            | number  | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "scriptId": "3001",
    "title": "半条被子",
    "eraBackground": "1934年11月 · 湖南汝城沙洲村",
    "roleBriefing": "你是红军长征队伍中的一名卫生员……",
    "taskGoal": "在部队出发前完成借宿善后……",
    "initMorale": 3,
    "rewardRelic": { "relicId": "2001", "relicName": "半条被子" }
  },
  "timestamp": 1734262200000
}
```

---

### 2.3 开始或恢复闯关

#### 2.3.1 基本信息

> 请求路径：/api/play/scripts/{scriptId}/start
>
> 请求方式：POST
>
> 接口描述：开始新局或恢复已有断点，版本变更时清理旧断点并给出提示（需 `X-Request-Id`）

#### 2.3.2 请求参数

格式：路径参数

参数说明：

| 参数名   | 类型   | 是否必须 | 备注    |
| -------- | ------ | -------- | ------- |
| scriptId | string | 必须     | 剧本 ID |

请求参数样例：

```text
/api/play/scripts/3001/start
```

#### 2.3.3 响应数据

参数格式：application/json

参数说明：

| 参数名         | 类型   | 是否必须 | 备注                              |
| -------------- | ------ | -------- | --------------------------------- |
| code           | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message        | string | 必须     | 提示信息                          |
| data           | object | 非必须   | 闯关上下文                        |
| \|- checkpoint | object | 非必须   | 当前断点（CheckpointVO）          |
| \|- node       | object | 非必须   | 当前节点（NodeVO，不含答案/跳转） |
| \|- notice     | object | 非必须   | 变更提示（如 `SCRIPT_VERSION_CHANGED`）|
| timestamp      | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "checkpoint": {
      "checkpointId": "500001",
      "scriptId": "3001",
      "scriptVersion": 1,
      "currentNodeId": "3102",
      "currentMorale": 3
    },
    "node": {
      "nodeId": "3102",
      "nodeType": "STORY",
      "speakerName": "徐解秀",
      "content": "临别时，红军战士发现老乡家里连一床完整的被子都没有……",
      "options": []
    },
    "notice": null
  },
  "timestamp": 1734262200000
}
```

---

### 2.4 查询当前断点

#### 2.4.1 基本信息

> 请求路径：/api/play/scripts/{scriptId}/checkpoint
>
> 请求方式：GET
>
> 接口描述：查询当前剧本进行中的断点状态与当前节点数据

#### 2.4.2 请求参数

格式：路径参数

参数说明：

| 参数名   | 类型   | 是否必须 | 备注    |
| -------- | ------ | -------- | ------- |
| scriptId | string | 必须     | 剧本 ID |

请求参数样例：

```text
/api/play/scripts/3001/checkpoint
```

#### 2.4.3 响应数据

参数格式：application/json

参数说明：

| 参数名         | 类型   | 是否必须 | 备注                              |
| -------------- | ------ | -------- | --------------------------------- |
| code           | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message        | string | 必须     | 提示信息                          |
| data           | object | 非必须   | 断点与节点信息                    |
| \|- checkpoint | object | 非必须   | 断点对象（CheckpointVO）          |
| \|- node       | object | 非必须   | 节点对象（NodeVO）                |
| timestamp      | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "checkpoint": {
      "checkpointId": "500001",
      "scriptId": "3001",
      "currentNodeId": "3103",
      "currentMorale": 3
    },
    "node": {
      "nodeId": "3103",
      "nodeType": "QUIZ",
      "questionType": "SINGLE",
      "content": "她们应该怎么做？"
    }
  },
  "timestamp": 1734262200000
}
```

---

### 2.5 剧情与搜证节点推进

#### 2.5.1 基本信息

> 请求路径：/api/play/scripts/{scriptId}/nodes/{nodeId}/advance
>
> 请求方式：POST
>
> 接口描述：推进 `STORY`（含跳过已读）或 `CLUE`（点击热区收集线索）节点（需 `X-Request-Id`）

#### 2.5.2 请求参数

格式：路径参数 + application/json

参数说明：

| 参数名   | 类型    | 是否必须 | 备注                         |
| -------- | ------- | -------- | ---------------------------- |
| scriptId | string  | 必须     | 路径参数：剧本 ID            |
| nodeId   | string  | 必须     | 路径参数：当前节点 ID        |
| clueId   | string  | 非必须   | 请求体：`CLUE` 节点必填线索ID|
| skip     | boolean | 非必须   | 请求体：是否跳过已播放节点   |

请求参数样例：

```json
{
  "clueId": "clue_01",
  "skip": false
}
```

#### 2.5.3 响应数据

参数格式：application/json

参数说明：

| 参数名         | 类型    | 是否必须 | 备注                              |
| -------------- | ------- | -------- | --------------------------------- |
| code           | number  | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message        | string  | 必须     | 提示信息                          |
| data           | object  | 非必须   | 推进结果                          |
| \|- checkpoint | object  | 非必须   | 更新后的断点                      |
| \|- node       | object  | 非必须   | 当前/下一节点                     |
| \|- advanced   | boolean | 非必须   | 是否已推进至下一节点              |
| timestamp      | number  | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "checkpoint": { "currentNodeId": "3103", "currentMorale": 3 },
    "node": { "nodeId": "3103", "nodeType": "QUIZ" },
    "advanced": true
  },
  "timestamp": 1734262200000
}
```

---

### 2.6 决策节点提交答案

#### 2.6.1 基本信息

> 请求路径：/api/play/scripts/{scriptId}/nodes/{nodeId}/answer
>
> 请求方式：POST
>
> 接口描述：提交 `SINGLE` / `MULTI` / `SORT` / `CIPHER` 答案，由服务端判分、扣士气、计算星火及流转分支（需 `X-Request-Id`）

#### 2.6.2 请求参数

格式：路径参数 + application/json

参数说明：

| 参数名             | 类型     | 是否必须 | 备注                              |
| ------------------ | -------- | -------- | --------------------------------- |
| scriptId           | string   | 必须     | 路径参数：剧本 ID                 |
| nodeId             | string   | 必须     | 路径参数：当前 `QUIZ` 节点 ID     |
| answer             | object   | 必须     | 请求体：作答载荷                  |
| \|- optionKey      | string   | 非必须   | 单选题所选 Key                    |
| \|- optionKeys     | string[] | 非必须   | 多选题所选 Key 列表               |
| \|- orderedOptionKeys | string[] | 非必须 | 排序题有序 Key 列表               |
| \|- text           | string   | 非必须   | 破译/填空题文本                   |

请求参数样例：

```json
{
  "answer": {
    "optionKey": "B"
  }
}
```

#### 2.6.3 响应数据

参数格式：application/json

参数说明：

| 参数名             | 类型    | 是否必须 | 备注                              |
| ------------------ | ------- | -------- | --------------------------------- |
| code               | number  | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message            | string  | 必须     | 提示信息                          |
| data               | object  | 非必须   | 判分结果（AnswerResultVO）        |
| \|- correct        | boolean | 非必须   | 是否回答正确                      |
| \|- morale         | object  | 非必须   | 士气变化 `{ before, after }`      |
| \|- star           | object  | 非必须   | 星火变动 `{ delta, todayTotal, cap, capReached }` |
| \|- counterfactual | object  | 非必须   | 答错时返回的假设推演分支节点      |
| \|- analysis       | object  | 非必须   | 史实解析 `{ historicalAnalysis }` |
| \|- nextNode       | object  | 非必须   | 答对时的下一节点                  |
| \|- settlement     | object  | 非必须   | 到达 `ENDING` 时的通关结算数据    |
| timestamp          | number  | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "correct": true,
    "morale": { "before": 3, "after": 3 },
    "star": { "delta": 10, "todayTotal": 10, "cap": 200, "capReached": false },
    "counterfactual": null,
    "analysis": { "historicalAnalysis": "三名女红军将唯一一床被子剪下一半留给徐解秀。" },
    "nextNode": { "nodeId": "3105", "nodeType": "ENDING" },
    "settlement": { "score": 100, "stars": 3, "rating": "绝密交通员" }
  },
  "timestamp": 1734262200000
}
```

---

### 2.7 士气归零重整

#### 2.7.1 基本信息

> 请求路径：/api/play/scripts/{scriptId}/reset
>
> 请求方式：POST
>
> 接口描述：当士气归零时恢复初始士气并从最近检查点继续（需 `X-Request-Id`）

#### 2.7.2 请求参数

格式：路径参数

参数说明：

| 参数名   | 类型   | 是否必须 | 备注    |
| -------- | ------ | -------- | ------- |
| scriptId | string | 必须     | 剧本 ID |

请求参数样例：

```text
/api/play/scripts/3001/reset
```

#### 2.7.3 响应数据

参数格式：application/json

参数说明：

| 参数名         | 类型   | 是否必须 | 备注                              |
| -------------- | ------ | -------- | --------------------------------- |
| code           | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message        | string | 必须     | 提示信息                          |
| data           | object | 非必须   | 重整后的断点与节点                |
| \|- checkpoint | object | 非必须   | 断点对象                          |
| \|- node       | object | 非必须   | 当前检查点节点                    |
| timestamp      | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "checkpoint": { "currentMorale": 3, "currentNodeId": "3101" },
    "node": { "nodeId": "3101", "nodeType": "START" }
  },
  "timestamp": 1734262200000
}
```

---

## 3. 档案、复盘与排行榜

### 3.1 分页查询信物图鉴

#### 3.1.1 基本信息

> 请求路径：/api/archive/relics
>
> 请求方式：GET
>
> 接口描述：分页获取启用信物列表，未解锁信物隐藏高清图片并返回获取提示

#### 3.1.2 请求参数

格式：Query 参数

参数说明：

| 参数名    | 类型   | 是否必须 | 备注           |
| --------- | ------ | -------- | -------------- |
| chapterId | string | 非必须   | 按历史时期筛选 |
| page      | number | 非必须   | 页码（默认 1） |
| size      | number | 非必须   | 每页条数（默认20）|

请求参数样例：

```text
/api/archive/relics?chapterId=1001&page=1&size=20
```

#### 3.1.3 响应数据

参数格式：application/json

参数说明：

| 参数名            | 类型      | 是否必须 | 备注                              |
| ----------------- | --------- | -------- | --------------------------------- |
| code              | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message           | string    | 必须     | 提示信息                          |
| data              | object    | 非必须   | 分页数据                          |
| \|- records       | object[ ] | 非必须   | 信物列表（RelicVO）               |
| \|- \|- relicId   | string    | 非必须   | 信物 ID                           |
| \|- \|- relicName | string    | 非必须   | 信物名称                          |
| \|- \|- unlocked  | boolean   | 非必须   | 是否已解锁                        |
| \|- \|- imageUrl  | string    | 非必须   | 高清图 URL（未解锁返回 null）     |
| \|- \|- unlockHint| string    | 非必须   | 获取线索提示                      |
| \|- total         | number    | 非必须   | 总记录数                          |
| timestamp         | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "records": [
      {
        "relicId": "2001",
        "relicName": "半条被子",
        "unlocked": true,
        "imageUrl": "https://oss.example.com/relics/2001.png",
        "unlockHint": "通关《半条被子》解锁"
      }
    ],
    "total": 15
  },
  "timestamp": 1734262200000
}
```

---

### 3.2 查询信物详情

#### 3.2.1 基本信息

> 请求路径：/api/archive/relics/{relicId}
>
> 请求方式：GET
>
> 接口描述：查询已解锁信物的历史背景故事及关联剧本（未解锁返回 `30002`）

#### 3.2.2 请求参数

格式：路径参数

参数说明：

| 参数名  | 类型   | 是否必须 | 备注    |
| ------- | ------ | -------- | ------- |
| relicId | string | 必须     | 信物 ID |

请求参数样例：

```text
/api/archive/relics/2001
```

#### 3.2.3 响应数据

参数格式：application/json

参数说明：

| 参数名                 | 类型      | 是否必须 | 备注                              |
| ---------------------- | --------- | -------- | --------------------------------- |
| code                   | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message                | string    | 必须     | 提示信息                          |
| data                   | object    | 非必须   | 信物详情（RelicDetailVO）         |
| \|- relicId            | string    | 非必须   | 信物 ID                           |
| \|- relicName          | string    | 非必须   | 信物名称                          |
| \|- era                | string    | 非必须   | 所属年代                          |
| \|- historicalStory    | string    | 非必须   | 历史背景故事                      |
| \|- relatedScripts     | object[ ] | 非必须   | 关联剧本列表                      |
| timestamp              | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "relicId": "2001",
    "relicName": "半条被子",
    "era": "1934年11月",
    "historicalStory": "长征途中三名女红军与徐解秀老人的感人故事。",
    "relatedScripts": [{ "scriptId": "3001", "title": "半条被子" }]
  },
  "timestamp": 1734262200000
}
```

---

### 3.3 分页查询错题本

#### 3.3.1 基本信息

> 请求路径：/api/archive/wrong-book
>
> 请求方式：GET
>
> 接口描述：分页获取当前登录用户的历史错题摘要

#### 3.3.2 请求参数

格式：Query 参数

参数说明：

| 参数名   | 类型    | 是否必须 | 备注                 |
| -------- | ------- | -------- | -------------------- |
| mastered | boolean | 非必须   | 是否已掌握筛选       |
| page     | number  | 非必须   | 页码（默认 1）       |
| size     | number  | 非必须   | 每页条数（默认 20）  |

请求参数样例：

```text
/api/archive/wrong-book?mastered=false&page=1&size=20
```

#### 3.3.3 响应数据

参数格式：application/json

参数说明：

| 参数名                   | 类型      | 是否必须 | 备注                              |
| ------------------------ | --------- | -------- | --------------------------------- |
| code                     | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message                  | string    | 必须     | 提示信息                          |
| data                     | object    | 非必须   | 分页数据                          |
| \|- records              | object[ ] | 非必须   | 错题列表（WrongBookItemVO）       |
| \|- \|- wrongId          | string    | 非必须   | 错题记录 ID                       |
| \|- \|- scriptTitle      | string    | 非必须   | 所属剧本标题                      |
| \|- \|- questionSummary  | string    | 非必须   | 题干摘要                          |
| \|- \|- wrongCount       | number    | 非必须   | 累计错误次数                      |
| \|- \|- isMastered       | boolean   | 非必须   | 是否已掌握                        |
| \|- total                | number    | 非必须   | 总记录数                          |
| timestamp                | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "records": [
      {
        "wrongId": "600001",
        "scriptTitle": "半条被子",
        "questionSummary": "部队即将出发……",
        "wrongCount": 1,
        "isMastered": false
      }
    ],
    "total": 1
  },
  "timestamp": 1734262200000
}
```

---

### 3.4 查询错题详情与重演上下文

#### 3.4.1 基本信息

> 请求路径：/api/archive/wrong-book/{wrongId}
>
> 请求方式：GET
>
> 接口描述：获取单条错题的上次错误答案、解析快照与重演题目上下文（不含标准答案与跳转目标）

#### 3.4.2 请求参数

格式：路径参数

参数说明：

| 参数名  | 类型   | 是否必须 | 备注        |
| ------- | ------ | -------- | ----------- |
| wrongId | string | 必须     | 错题记录 ID |

请求参数样例：

```text
/api/archive/wrong-book/600001
```

#### 3.4.3 响应数据

参数格式：application/json

参数说明：

| 参数名               | 类型   | 是否必须 | 备注                              |
| -------------------- | ------ | -------- | --------------------------------- |
| code                 | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message              | string | 必须     | 提示信息                          |
| data                 | object | 非必须   | 错题详情（WrongBookDetailVO）     |
| \|- wrongId          | string | 非必须   | 错题记录 ID                       |
| \|- lastWrongAnswer  | object | 非必须   | 上次作答内容                      |
| \|- analysisSnapshot | string | 非必须   | 史实解析快照                      |
| \|- replayContext    | object | 非必须   | 重演节点与选项（不含答案）        |
| timestamp            | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "wrongId": "600001",
    "lastWrongAnswer": { "optionKey": "A" },
    "analysisSnapshot": "史实依据：……",
    "replayContext": { "nodeId": "3103", "options": [] }
  },
  "timestamp": 1734262200000
}
```

---

### 3.5 提交错题情景重演

#### 3.5.1 基本信息

> 请求路径：/api/archive/wrong-book/{wrongId}/replay
>
> 请求方式：POST
>
> 接口描述：以 `scene_type=2` 隔离执行错题重演判分，不改士气与断点、不计星火（需 `X-Request-Id`）

#### 3.5.2 请求参数

格式：路径参数 + application/json

参数说明：

| 参数名  | 类型   | 是否必须 | 备注                    |
| ------- | ------ | -------- | ----------------------- |
| wrongId | string | 必须     | 路径参数：错题记录 ID   |
| answer  | object | 必须     | 请求体：作答载荷（同2.6.2）|

请求参数样例：

```json
{
  "answer": {
    "optionKey": "B"
  }
}
```

#### 3.5.3 响应数据

参数格式：application/json

参数说明：

| 参数名          | 类型    | 是否必须 | 备注                              |
| --------------- | ------- | -------- | --------------------------------- |
| code            | number  | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message         | string  | 必须     | 提示信息                          |
| data            | object  | 非必须   | 重演判分结果（ReplayResultVO）    |
| \|- correct     | boolean | 非必须   | 本次重演是否正确                  |
| \|- analysis    | object  | 非必须   | 史实解析                          |
| \|- isMastered  | boolean | 非必须   | 当前掌握状态                      |
| \|- wrongCount  | number  | 非必须   | 累计错误次数                      |
| timestamp       | number  | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "correct": true,
    "analysis": { "historicalAnalysis": "……" },
    "isMastered": true,
    "wrongCount": 1
  },
  "timestamp": 1734262200000
}
```

---

### 3.6 标记错题掌握状态

#### 3.6.1 基本信息

> 请求路径：/api/archive/wrong-book/{wrongId}/mastered
>
> 请求方式：PATCH
>
> 接口描述：标记或撤销错题已掌握状态（标记已掌握要求最近一次重演正确）

#### 3.6.2 请求参数

格式：路径参数 + application/json

参数说明：

| 参数名   | 类型    | 是否必须 | 备注                  |
| -------- | ------- | -------- | --------------------- |
| wrongId  | string  | 必须     | 路径参数：错题记录 ID |
| mastered | boolean | 必须     | 请求体：是否已掌握    |

请求参数样例：

```json
{
  "mastered": true
}
```

#### 3.6.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | null                              |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": null,
  "timestamp": 1734262200000
}
```

---

### 3.7 分页查询通关记录

#### 3.7.1 基本信息

> 请求路径：/api/archive/records
>
> 请求方式：GET
>
> 接口描述：分页获取当前登录用户的剧本最佳通关成绩（按剧本版本隔离）

#### 3.7.2 请求参数

格式：Query 参数

参数说明：

| 参数名 | 类型   | 是否必须 | 备注               |
| ------ | ------ | -------- | ------------------ |
| page   | number | 非必须   | 页码（默认 1）     |
| size   | number | 非必须   | 每页条数（默认20） |

请求参数样例：

```text
/api/archive/records?page=1&size=20
```

#### 3.7.3 响应数据

参数格式：application/json

参数说明：

| 参数名                | 类型      | 是否必须 | 备注                              |
| --------------------- | --------- | -------- | --------------------------------- |
| code                  | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message               | string    | 必须     | 提示信息                          |
| data                  | object    | 非必须   | 分页数据                          |
| \|- records           | object[ ] | 非必须   | 通关记录列表（ScriptRecordVO）    |
| \|- \|- scriptId      | string    | 非必须   | 剧本 ID                           |
| \|- \|- scriptTitle   | string    | 非必须   | 剧本标题                          |
| \|- \|- scriptVersion | number    | 非必须   | 剧本版本号                        |
| \|- \|- bestScore     | number    | 非必须   | 最高得分                          |
| \|- \|- bestRating    | string    | 非必须   | 最高评级                          |
| \|- total             | number    | 非必须   | 总记录数                          |
| timestamp             | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "records": [
      {
        "scriptId": "3001",
        "scriptTitle": "半条被子",
        "scriptVersion": 1,
        "bestScore": 96,
        "bestRating": "绝密交通员"
      }
    ],
    "total": 1
  },
  "timestamp": 1734262200000
}
```

---

### 3.8 查询星火排行榜

#### 3.8.1 基本信息

> 请求路径：/api/leaderboard
>
> 请求方式：GET
>
> 接口描述：获取自然周榜或累计总榜前 50 名及个人排名与分差

#### 3.8.2 请求参数

格式：Query 参数

参数说明：

| 参数名 | 类型   | 是否必须 | 备注                            |
| ------ | ------ | -------- | ------------------------------- |
| period | string | 非必须   | `week`（周榜）或 `total`（总榜）|
| limit  | number | 非必须   | 返回条数（默认 50）             |

请求参数样例：

```text
/api/leaderboard?period=week&limit=50
```

#### 3.8.3 响应数据

参数格式：application/json

参数说明：

| 参数名             | 类型      | 是否必须 | 备注                              |
| ------------------ | --------- | -------- | --------------------------------- |
| code               | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message            | string    | 必须     | 提示信息                          |
| data               | object    | 非必须   | 榜单数据（LeaderboardVO）         |
| \|- period         | string    | 非必须   | 榜单类型                          |
| \|- items          | object[ ] | 非必须   | 榜单用户列表                      |
| \|- \|- rank       | number    | 非必须   | 排名                              |
| \|- \|- nickname   | string    | 非必须   | 昵称                              |
| \|- \|- titleName  | string    | 非必须   | 成长称号                          |
| \|- \|- spark      | number    | 非必须   | 星火值                            |
| \|- self           | object    | 非必须   | 当前用户排名 `{ rank, spark, gapToPrevious }` |
| timestamp          | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "period": "week",
    "items": [
      {
        "rank": 1,
        "nickname": "星火少年",
        "titleName": "红色交通员",
        "spark": 520
      }
    ],
    "self": { "rank": 12, "spark": 180, "gapToPrevious": 20 }
  },
  "timestamp": 1734262200000
}
```

---

## 4. 后台内容编排管理（需 `ROLE_ADMIN`）

### 4.1 查询历史时期列表

#### 4.1.1 基本信息

> 请求路径：/api/admin/chapters
>
> 请求方式：GET
>
> 接口描述：获取全部历史时期列表（按排序序号升序）

#### 4.1.2 请求参数

无

#### 4.1.3 响应数据

参数格式：application/json

参数说明：

| 参数名           | 类型      | 是否必须 | 备注                              |
| ---------------- | --------- | -------- | --------------------------------- |
| code             | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message          | string    | 必须     | 提示信息                          |
| data             | object[ ] | 非必须   | 历史时期列表                      |
| \|- chapterId    | string    | 非必须   | 时期 ID                           |
| \|- chapterName  | string    | 非必须   | 时期名称                          |
| \|- description  | string    | 非必须   | 时期简介                          |
| \|- sortOrder    | number    | 非必须   | 排序序号                          |
| \|- status       | number    | 非必须   | 状态（1 启用 / 0 禁用）           |
| timestamp        | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": [
    {
      "chapterId": "1001",
      "chapterName": "星火燎原",
      "description": "土地革命时期",
      "sortOrder": 1,
      "status": 1
    }
  ],
  "timestamp": 1734262200000
}
```

---

### 4.2 新建历史时期

#### 4.2.1 基本信息

> 请求路径：/api/admin/chapters
>
> 请求方式：POST
>
> 接口描述：新建历史时期并记录审计日志

#### 4.2.2 请求参数

格式：application/json

参数说明：

| 参数名      | 类型   | 是否必须 | 备注                  |
| ----------- | ------ | -------- | --------------------- |
| chapterName | string | 必须     | 时期名称              |
| description | string | 非必须   | 时期简介              |
| sortOrder   | number | 必须     | 排序序号              |
| status      | number | 非必须   | 状态（1 启用 / 0 禁用）|

请求参数样例：

```json
{
  "chapterName": "保家卫国",
  "description": "抗美援朝时期",
  "sortOrder": 5,
  "status": 1
}
```

#### 4.2.3 响应数据

参数格式：application/json

参数说明：

| 参数名        | 类型   | 是否必须 | 备注                              |
| ------------- | ------ | -------- | --------------------------------- |
| code          | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message       | string | 必须     | 提示信息                          |
| data          | object | 非必须   | 新建的时期对象                    |
| \|- chapterId | string | 非必须   | 时期 ID                           |
| timestamp     | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": { "chapterId": "2126670672913543170", "chapterName": "保家卫国" },
  "timestamp": 1734262200000
}
```

---

### 4.3 修改历史时期

#### 4.3.1 基本信息

> 请求路径：/api/admin/chapters/{chapterId}
>
> 请求方式：PUT
>
> 接口描述：修改历史时期信息并记录审计日志

#### 4.3.2 请求参数

格式：路径参数 + application/json

参数说明：

| 参数名      | 类型   | 是否必须 | 备注                 |
| ----------- | ------ | -------- | -------------------- |
| chapterId   | string | 必须     | 路径参数：时期 ID    |
| chapterName | string | 必须     | 请求体：时期名称     |
| description | string | 非必须   | 请求体：时期简介     |
| sortOrder   | number | 必须     | 请求体：排序序号     |
| status      | number | 非必须   | 请求体：状态         |

请求参数样例：

```json
{
  "chapterName": "保家卫国",
  "description": "抗美援朝时期",
  "sortOrder": 5,
  "status": 1
}
```

#### 4.3.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | 修改后的时期对象                  |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": { "chapterId": "1005", "chapterName": "保家卫国" },
  "timestamp": 1734262200000
}
```

---

### 4.4 删除空历史时期

#### 4.4.1 基本信息

> 请求路径：/api/admin/chapters/{chapterId}
>
> 请求方式：DELETE
>
> 接口描述：删除无剧本关联的空历史时期（存在剧本时返回 `40006`）

#### 4.4.2 请求参数

格式：路径参数

参数说明：

| 参数名    | 类型   | 是否必须 | 备注    |
| --------- | ------ | -------- | ------- |
| chapterId | string | 必须     | 时期 ID |

请求参数样例：

```text
/api/admin/chapters/1005
```

#### 4.4.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | null                              |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": null,
  "timestamp": 1734262200000
}
```

---

### 4.5 分页查询剧本列表

#### 4.5.1 基本信息

> 请求路径：/api/admin/scripts
>
> 请求方式：GET
>
> 接口描述：后台分页查询剧本列表（支持时期、状态、关键词筛选）

#### 4.5.2 请求参数

格式：Query 参数

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                      |
| --------- | ------ | -------- | ------------------------- |
| chapterId | string | 非必须   | 历史时期 ID               |
| status    | number | 非必须   | 状态（0 草稿 / 1 上架 / 2 下架）|
| keyword   | string | 非必须   | 标题关键词                |
| page      | number | 非必须   | 页码（默认 1）            |
| size      | number | 非必须   | 每页条数（默认 20）       |

请求参数样例：

```text
/api/admin/scripts?chapterId=1001&status=1&page=1&size=20
```

#### 4.5.3 响应数据

参数格式：application/json

参数说明：

| 参数名               | 类型      | 是否必须 | 备注                              |
| -------------------- | --------- | -------- | --------------------------------- |
| code                 | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message              | string    | 必须     | 提示信息                          |
| data                 | object    | 非必须   | 分页数据                          |
| \|- records          | object[ ] | 非必须   | 剧本列表（AdminScriptListItemVO） |
| \|- total            | number    | 非必须   | 总记录数                          |
| timestamp            | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "records": [
      {
        "scriptId": "3001",
        "scriptGroupId": "3001",
        "version": 1,
        "isCurrent": true,
        "title": "半条被子",
        "status": 1
      }
    ],
    "total": 20
  },
  "timestamp": 1734262200000
}
```

---

### 4.6 新建草稿剧本

#### 4.6.1 基本信息

> 请求路径：/api/admin/scripts
>
> 请求方式：POST
>
> 接口描述：新建草稿剧本（强制初始为草稿状态，同章节当前版本排序唯一）

#### 4.6.2 请求参数

格式：application/json

参数说明：

| 参数名            | 类型    | 是否必须 | 备注               |
| ----------------- | ------- | -------- | ------------------ |
| chapterId         | string  | 必须     | 所属时期 ID        |
| title             | string  | 必须     | 剧本标题           |
| sortOrder         | number  | 必须     | 排序序号           |
| summary           | string  | 非必须   | 剧本简介           |
| eraBackground     | string  | 非必须   | 时代背景           |
| roleBriefing      | string  | 非必须   | 角色简报           |
| taskGoal          | string  | 非必须   | 任务目标           |
| estimatedMinutes  | number  | 非必须   | 预计耗时（分钟）   |
| initMorale        | number  | 非必须   | 初始士气           |
| isFreeTrial       | boolean | 非必须   | 是否游客免登录试玩 |
| rewardRelicId     | string  | 非必须   | 奖励信物 ID        |
| firstClearSpark   | number  | 非必须   | 首通奖励星火       |
| perfectClearSpark | number  | 非必须   | 满分额外星火       |
| closingQuote      | string  | 非必须   | 结语名言           |

请求参数样例：

```json
{
  "chapterId": "1002",
  "title": "半条被子",
  "sortOrder": 1,
  "eraBackground": "1934年11月 · 湖南汝城沙洲村",
  "initMorale": 3,
  "isFreeTrial": false,
  "rewardRelicId": "2001"
}
```

#### 4.6.3 响应数据

参数格式：application/json

参数说明：

| 参数名       | 类型   | 是否必须 | 备注                              |
| ------------ | ------ | -------- | --------------------------------- |
| code         | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message      | string | 必须     | 提示信息                          |
| data         | object | 非必须   | 新建的剧本对象                    |
| \|- scriptId | string | 非必须   | 剧本 ID                           |
| timestamp    | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": { "scriptId": "3001", "title": "半条被子", "version": 1, "status": 0 },
  "timestamp": 1734262200000
}
```

---

### 4.7 查询剧本完整配置

#### 4.7.1 基本信息

> 请求路径：/api/admin/scripts/{scriptId}
>
> 请求方式：GET
>
> 接口描述：获取剧本完整编排详情（含节点、选项跳转 `targetNodeId` 及答案配置，仅管理端）

#### 4.7.2 请求参数

格式：路径参数

参数说明：

| 参数名   | 类型   | 是否必须 | 备注    |
| -------- | ------ | -------- | ------- |
| scriptId | string | 必须     | 剧本 ID |

请求参数样例：

```text
/api/admin/scripts/3001
```

#### 4.7.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型      | 是否必须 | 备注                              |
| --------- | --------- | -------- | --------------------------------- |
| code      | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string    | 必须     | 提示信息                          |
| data      | object    | 非必须   | 完整剧本配置（AdminScriptDetailVO）|
| \|- nodes | object[ ] | 非必须   | 节点详情列表（AdminNodeVO）       |
| timestamp | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "scriptId": "3001",
    "title": "半条被子",
    "nodes": []
  },
  "timestamp": 1734262200000
}
```

---

### 4.8 修改剧本元数据

#### 4.8.1 基本信息

> 请求路径：/api/admin/scripts/{scriptId}
>
> 请求方式：PUT
>
> 接口描述：修改剧本基础元数据（不直接接收 `status` 字段）

#### 4.8.2 请求参数

格式：路径参数 + application/json

参数说明：

| 参数名   | 类型   | 是否必须 | 备注                       |
| -------- | ------ | -------- | -------------------------- |
| scriptId | string | 必须     | 路径参数：剧本 ID          |
| title    | string | 必须     | 请求体：字段同 4.6.2       |

请求参数样例：

```json
{
  "chapterId": "1002",
  "title": "半条被子（修订）",
  "sortOrder": 1
}
```

#### 4.8.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | 更新后的剧本对象                  |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": { "scriptId": "3001", "title": "半条被子（修订）" },
  "timestamp": 1734262200000
}
```

---

### 4.9 生成剧本新草稿版本

#### 4.9.1 基本信息

> 请求路径：/api/admin/scripts/{scriptId}/versions
>
> 请求方式：POST
>
> 接口描述：基于当前剧本深拷贝节点、选项、答案与素材关联，生成 `version+1` 的新草稿版本

#### 4.9.2 请求参数

格式：路径参数

参数说明：

| 参数名   | 类型   | 是否必须 | 备注      |
| -------- | ------ | -------- | --------- |
| scriptId | string | 必须     | 原剧本 ID |

请求参数样例：

```text
/api/admin/scripts/3001/versions
```

#### 4.9.3 响应数据

参数格式：application/json

参数说明：

| 参数名       | 类型   | 是否必须 | 备注                              |
| ------------ | ------ | -------- | --------------------------------- |
| code         | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message      | string | 必须     | 提示信息                          |
| data         | object | 非必须   | 新版本剧本信息                    |
| \|- scriptId | string | 非必须   | 新剧本 ID                         |
| \|- version  | number | 非必须   | 新版本号                          |
| timestamp    | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": { "scriptId": "3002", "version": 2, "status": 0 },
  "timestamp": 1734262200000
}
```

---

### 4.10 执行剧本 DAG 校验

#### 4.10.1 基本信息

> 请求路径：/api/admin/scripts/{scriptId}/validate
>
> 请求方式：POST
>
> 接口描述：执行发布前 7 项 DAG 连通性与受控回环校验（不改变剧本状态）

#### 4.10.2 请求参数

格式：路径参数

参数说明：

| 参数名   | 类型   | 是否必须 | 备注    |
| -------- | ------ | -------- | ------- |
| scriptId | string | 必须     | 剧本 ID |

请求参数样例：

```text
/api/admin/scripts/3001/validate
```

#### 4.10.3 响应数据

参数格式：application/json

参数说明：

| 参数名     | 类型      | 是否必须 | 备注                              |
| ---------- | --------- | -------- | --------------------------------- |
| code       | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message    | string    | 必须     | 提示信息                          |
| data       | object    | 非必须   | 校验结果（PublishResultVO）       |
| \|- valid  | boolean   | 非必须   | 是否通过校验                      |
| \|- errors | object[ ] | 非必须   | 异常节点明细 `{ nodeId, field, message }` |
| timestamp  | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "valid": true,
    "errors": []
  },
  "timestamp": 1734262200000
}
```

---

### 4.11 校验并上架剧本

#### 4.11.1 基本信息

> 请求路径：/api/admin/scripts/{scriptId}/publish
>
> 请求方式：POST
>
> 接口描述：执行 DAG 校验，通过后将剧本状态置为已上架并记录审计日志

#### 4.11.2 请求参数

格式：路径参数

参数说明：

| 参数名   | 类型   | 是否必须 | 备注    |
| -------- | ------ | -------- | ------- |
| scriptId | string | 必须     | 剧本 ID |

请求参数样例：

```text
/api/admin/scripts/3001/publish
```

#### 4.11.3 响应数据

参数格式：application/json

参数说明：

| 参数名     | 类型      | 是否必须 | 备注                              |
| ---------- | --------- | -------- | --------------------------------- |
| code       | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message    | string    | 必须     | 提示信息                          |
| data       | object    | 非必须   | 发布结果（PublishResultVO）       |
| \|- valid  | boolean   | 非必须   | 是否上架成功                      |
| \|- errors | object[ ] | 非必须   | 拦截错误列表                      |
| timestamp  | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": { "valid": true, "errors": [] },
  "timestamp": 1734262200000
}
```

---

### 4.12 下架剧本

#### 4.12.1 基本信息

> 请求路径：/api/admin/scripts/{scriptId}/unpublish
>
> 请求方式：POST
>
> 接口描述：下架已发布剧本（已有未过期断点的用户仍可继续完成）

#### 4.12.2 请求参数

格式：路径参数

参数说明：

| 参数名   | 类型   | 是否必须 | 备注    |
| -------- | ------ | -------- | ------- |
| scriptId | string | 必须     | 剧本 ID |

请求参数样例：

```text
/api/admin/scripts/3001/unpublish
```

#### 4.12.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | null                              |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": null,
  "timestamp": 1734262200000
}
```

---

### 4.13 删除草稿剧本

#### 4.13.1 基本信息

> 请求路径：/api/admin/scripts/{scriptId}
>
> 请求方式：DELETE
>
> 接口描述：仅允许删除草稿状态的剧本

#### 4.13.2 请求参数

格式：路径参数

参数说明：

| 参数名   | 类型   | 是否必须 | 备注    |
| -------- | ------ | -------- | ------- |
| scriptId | string | 必须     | 剧本 ID |

请求参数样例：

```text
/api/admin/scripts/3002
```

#### 4.13.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | null                              |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": null,
  "timestamp": 1734262200000
}
```

---

### 4.14 批量导入草稿节点

#### 4.14.1 基本信息

> 请求路径：/api/admin/scripts/{scriptId}/import
>
> 请求方式：POST
>
> 接口描述：通过 `.json` 或 `.xlsx`（≤ 5MB）批量导入草稿节点，任一行校验失败整体回滚

#### 4.14.2 请求参数

格式：路径参数 + multipart/form-data

参数说明：

| 参数名    | 类型    | 是否必须 | 备注                        |
| --------- | ------- | -------- | --------------------------- |
| scriptId  | string  | 必须     | 路径参数：草稿剧本 ID       |
| file      | file    | 必须     | `.json` 或 `.xlsx` 文件     |
| overwrite | boolean | 非必须   | 是否显式覆盖同 ID 节点      |

请求参数样例：

```text
FormData: file=@nodes.xlsx, overwrite=false
```

#### 4.14.3 响应数据

参数格式：application/json

参数说明：

| 参数名        | 类型      | 是否必须 | 备注                              |
| ------------- | --------- | -------- | --------------------------------- |
| code          | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message       | string    | 必须     | 提示信息                          |
| data          | object    | 非必须   | 导入结果（ImportResultVO）        |
| \|- success   | boolean   | 非必须   | 是否全部成功                      |
| \|- total     | number    | 非必须   | 总行数                            |
| \|- succeeded | number    | 非必须   | 成功行数                          |
| \|- failed    | number    | 非必须   | 失败行数                          |
| \|- rowErrors | object[ ] | 非必须   | 错误明细 `{ row, field, message }`|
| timestamp     | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "success": true,
    "total": 10,
    "succeeded": 10,
    "failed": 0,
    "rowErrors": []
  },
  "timestamp": 1734262200000
}
```

---

### 4.15 查询剧本节点列表

#### 4.15.1 基本信息

> 请求路径：/api/admin/scripts/{scriptId}/nodes
>
> 请求方式：GET
>
> 接口描述：查询剧本下所有节点及其选项、答案配置和媒体绑定

#### 4.15.2 请求参数

格式：路径参数

参数说明：

| 参数名   | 类型   | 是否必须 | 备注    |
| -------- | ------ | -------- | ------- |
| scriptId | string | 必须     | 剧本 ID |

请求参数样例：

```text
/api/admin/scripts/3001/nodes
```

#### 4.15.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型      | 是否必须 | 备注                              |
| --------- | --------- | -------- | --------------------------------- |
| code      | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string    | 必须     | 提示信息                          |
| data      | object[ ] | 非必须   | 节点详情列表（AdminNodeVO）       |
| timestamp | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": [
    {
      "nodeId": "3101",
      "nodeType": "START",
      "content": "故事开始……",
      "sortOrder": 1
    }
  ],
  "timestamp": 1734262200000
}
```

---

### 4.16 新建剧本节点

#### 4.16.1 基本信息

> 请求路径：/api/admin/scripts/{scriptId}/nodes
>
> 请求方式：POST
>
> 接口描述：在草稿剧本下新建节点（已上架版本禁止新增结构，返回 `40005`）

#### 4.16.2 请求参数

格式：路径参数 + application/json

参数说明：

| 参数名               | 类型   | 是否必须 | 备注                              |
| -------------------- | ------ | -------- | --------------------------------- |
| scriptId             | string | 必须     | 路径参数：剧本 ID                 |
| nodeType             | string | 必须     | `START`/`STORY`/`CLUE`/`QUIZ`/`COUNTERFACTUAL`/`ENDING` |
| speakerName          | string | 非必须   | 说话人名称                        |
| content              | string | 必须     | 节点文本或 `CLUE` JSON            |
| questionType         | string | 非必须   | `SINGLE`/`MULTI`/`SORT`/`CIPHER`  |
| defaultNextNodeId    | string | 非必须   | 默认下一节点 ID                   |
| counterfactualNodeId | string | 非必须   | 错选推演分支节点 ID               |
| sortOrder            | number | 必须     | 排序序号                          |

请求参数样例：

```json
{
  "nodeType": "STORY",
  "speakerName": "徐解秀",
  "content": "快进屋烤烤火吧。",
  "sortOrder": 2
}
```

#### 4.16.3 响应数据

参数格式：application/json

参数说明：

| 参数名     | 类型   | 是否必须 | 备注                              |
| ---------- | ------ | -------- | --------------------------------- |
| code       | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message    | string | 必须     | 提示信息                          |
| data       | object | 非必须   | 新建的节点对象                    |
| \|- nodeId | string | 非必须   | 节点 ID                           |
| timestamp  | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": { "nodeId": "3102", "nodeType": "STORY" },
  "timestamp": 1734262200000
}
```

---

### 4.17 修改剧本节点

#### 4.17.1 基本信息

> 请求路径：/api/admin/nodes/{nodeId}
>
> 请求方式：PUT
>
> 接口描述：修改节点信息（已上架剧本仅允许热改 `content` 和 `speakerName`）

#### 4.17.2 请求参数

格式：路径参数 + application/json

参数说明：

| 参数名      | 类型   | 是否必须 | 备注                 |
| ----------- | ------ | -------- | -------------------- |
| nodeId      | string | 必须     | 路径参数：节点 ID    |
| speakerName | string | 非必须   | 说话人名称           |
| content     | string | 非必须   | 节点文本或 CLUE JSON |

请求参数样例：

```json
{
  "speakerName": "徐解秀",
  "content": "修订后的对白内容。"
}
```

#### 4.17.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | 更新后的节点对象                  |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": { "nodeId": "3102" },
  "timestamp": 1734262200000
}
```

---

### 4.18 删除草稿节点

#### 4.18.1 基本信息

> 请求路径：/api/admin/nodes/{nodeId}
>
> 请求方式：DELETE
>
> 接口描述：删除草稿剧本中的节点

#### 4.18.2 请求参数

格式：路径参数

参数说明：

| 参数名 | 类型   | 是否必须 | 备注    |
| ------ | ------ | -------- | ------- |
| nodeId | string | 必须     | 节点 ID |

请求参数样例：

```text
/api/admin/nodes/3102
```

#### 4.18.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | null                              |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": null,
  "timestamp": 1734262200000
}
```

---

### 4.19 节点选项管理（新增/修改/删除）

#### 4.19.1 基本信息

> 请求路径：
> - 新增：`/api/admin/nodes/{nodeId}/options`（`POST`）
> - 修改：`/api/admin/options/{optionId}`（`PUT`）
> - 删除：`/api/admin/options/{optionId}`（`DELETE`）
>
> 接口描述：管理草稿中 `QUIZ` 节点的选项及分支跳转目标 `targetNodeId`

#### 4.19.2 请求参数

格式：路径参数 + application/json（新增/修改时）

参数说明：

| 参数名       | 类型   | 是否必须 | 备注                   |
| ------------ | ------ | -------- | ---------------------- |
| optionKey    | string | 必须     | 选项标识（如 A/B/C/D） |
| optionText   | string | 必须     | 选项文案               |
| targetNodeId | string | 非必须   | 选中后的跳转目标节点ID |
| sortOrder    | number | 必须     | 排序序号               |

请求参数样例：

```json
{
  "optionKey": "B",
  "optionText": "剪下半条被子留给老乡",
  "targetNodeId": "3105",
  "sortOrder": 2
}
```

#### 4.19.3 响应数据

参数格式：application/json

参数说明：

| 参数名       | 类型   | 是否必须 | 备注                              |
| ------------ | ------ | -------- | --------------------------------- |
| code         | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message      | string | 必须     | 提示信息                          |
| data         | object | 非必须   | 选项对象（删除时为 null）         |
| timestamp    | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": { "optionId": "3202", "optionKey": "B" },
  "timestamp": 1734262200000
}
```

---

### 4.20 保存节点答案与解析

#### 4.20.1 基本信息

> 请求路径：/api/admin/nodes/{nodeId}/answer-config
>
> 请求方式：PUT
>
> 接口描述：配置 `QUIZ` 节点标准答案、破译别名及史实解析（仅草稿允许修改）

#### 4.20.2 请求参数

格式：路径参数 + application/json

参数说明：

| 参数名             | 类型   | 是否必须 | 备注                          |
| ------------------ | ------ | -------- | ----------------------------- |
| nodeId             | string | 必须     | 路径参数：节点 ID             |
| answerConfigJson   | string | 必须     | 结构化标准答案 JSON 字符串    |
| answerAliasesJson  | string | 非必须   | 破译/填空别名 JSON 数组字符串 |
| historicalAnalysis | string | 非必须   | 史实解析文本                  |

请求参数样例：

```json
{
  "answerConfigJson": "{\"correctOptionKeys\":[\"B\"]}",
  "answerAliasesJson": "[]",
  "historicalAnalysis": "三名女红军剪下半条被子留给徐解秀老人。"
}
```

#### 4.20.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | 答案配置对象                      |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": { "answerId": "3301", "nodeId": "3103" },
  "timestamp": 1734262200000
}
```

---

### 4.21 绑定节点素材槽位

#### 4.21.1 基本信息

> 请求路径：/api/admin/nodes/{nodeId}/media
>
> 请求方式：PUT
>
> 接口描述：为节点绑定或热更新展示槽位素材（`BG` / `LEFT_CHAR` / `RIGHT_CHAR` / `BGM`）

#### 4.21.2 请求参数

格式：路径参数 + application/json

参数说明：

| 参数名      | 类型      | 是否必须 | 备注                             |
| ----------- | --------- | -------- | -------------------------------- |
| nodeId      | string    | 必须     | 路径参数：节点 ID                |
| bindings    | object[ ] | 必须     | 槽位绑定列表                     |
| \|- slot    | string    | 必须     | `BG`/`LEFT_CHAR`/`RIGHT_CHAR`/`BGM` |
| \|- assetId | string    | 必须     | 素材 ID                          |

请求参数样例：

```json
{
  "bindings": [
    { "slot": "BG", "assetId": "7001" },
    { "slot": "LEFT_CHAR", "assetId": "7002" }
  ]
}
```

#### 4.21.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | object | 非必须   | null                              |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": null,
  "timestamp": 1734262200000
}
```

---

## 5. 后台资源、看板与系统运维（需 `ROLE_ADMIN`）

### 5.1 信物库管理（查询/新增/修改/删除）

#### 5.1.1 基本信息

> 请求路径：
> - 列表：`/api/admin/relics`（`GET`）
> - 新增：`/api/admin/relics`（`POST`）
> - 修改：`/api/admin/relics/{relicId}`（`PUT`）
> - 删除：`/api/admin/relics/{relicId}`（`DELETE`）
>
> 接口描述：维护历史信物图文、所属时期及启用状态（被剧本引用时删除返回 `40004`）

#### 5.1.2 请求参数

格式：application/json（新增/修改时）

参数说明：

| 参数名          | 类型    | 是否必须 | 备注              |
| --------------- | ------- | -------- | ----------------- |
| chapterId       | string  | 必须     | 所属历史时期 ID   |
| relicName       | string  | 必须     | 信物名称          |
| era             | string  | 非必须   | 年代              |
| unlockHint      | string  | 非必须   | 获取提示          |
| historicalStory | string  | 非必须   | 历史背景故事      |
| imageUrl        | string  | 必须     | 信物高清图 OSS URL|
| isEnabled       | boolean | 非必须   | 是否启用          |
| sortOrder       | number  | 非必须   | 排序序号          |

请求参数样例：

```json
{
  "chapterId": "1002",
  "relicName": "半条被子",
  "era": "1934年11月",
  "imageUrl": "https://oss.example.com/relics/2001.png",
  "isEnabled": true
}
```

#### 5.1.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型            | 是否必须 | 备注                              |
| --------- | --------------- | -------- | --------------------------------- |
| code      | number          | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string          | 必须     | 提示信息                          |
| data      | object/object[] | 非必须   | 信物对象或列表（删除时为 null）   |
| timestamp | number          | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": { "relicId": "2001", "relicName": "半条被子" },
  "timestamp": 1734262200000
}
```

---

### 5.2 素材库管理（列表/上传/删除）

#### 5.2.1 基本信息

> 请求路径：
> - 列表：`/api/admin/media`（`GET`）
> - 上传：`/api/admin/media`（`POST`，`multipart/form-data`）
> - 删除：`/api/admin/media/{assetId}`（`DELETE`）
>
> 接口描述：管理上传至阿里云 OSS 的图片（≤ 2MB）与音频（MP3 ≤ 5MB），被节点引用时删除返回 `40003`

#### 5.2.2 请求参数

格式：Query 参数（查询） / multipart/form-data（上传）

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                               |
| --------- | ------ | -------- | ---------------------------------- |
| type      | string | 非必须   | 列表筛选：`IMAGE` / `AUDIO`        |
| keyword   | string | 非必须   | 列表筛选：素材名称关键词           |
| file      | file   | 必须     | 上传文件（图片 JPG/PNG/WebP 或 MP3）|
| assetType | string | 必须     | 上传类型：`BG` / `CHAR` / `BGM`    |
| assetName | string | 非必须   | 上传素材显示名称                   |

请求参数样例：

```text
GET /api/admin/media?type=IMAGE&page=1&size=20
POST FormData: file=@bg.png, assetType=BG, assetName=沙洲村夜色
```

#### 5.2.3 响应数据

参数格式：application/json

参数说明：

| 参数名       | 类型   | 是否必须 | 备注                              |
| ------------ | ------ | -------- | --------------------------------- |
| code         | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message      | string | 必须     | 提示信息                          |
| data         | object | 非必须   | 素材分页结果或上传后的素材信息    |
| \|- assetId  | string | 非必须   | 素材 ID                           |
| \|- ossUrl   | string | 非必须   | 阿里云 OSS 访问地址               |
| timestamp    | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "assetId": "7001",
    "assetName": "沙洲村夜色",
    "ossUrl": "https://oss.example.com/media/7001.png"
  },
  "timestamp": 1734262200000
}
```

---

### 5.3 获取运营看板核心指标

#### 5.3.1 基本信息

> 请求路径：/api/admin/dashboard/overview
>
> 请求方式：GET
>
> 接口描述：统计累计注册用户数、当日活跃数（注册/游客分开）、累计推演次数及全站首次准确率（仅统计 `scene_type=1`）

#### 5.3.2 请求参数

格式：Query 参数

参数说明：

| 参数名 | 类型   | 是否必须 | 备注               |
| ------ | ------ | -------- | ------------------ |
| from   | string | 非必须   | 开始日期 `yyyy-MM-dd` |
| to     | string | 非必须   | 结束日期 `yyyy-MM-dd` |

请求参数样例：

```text
/api/admin/dashboard/overview?from=2026-12-01&to=2026-12-15
```

#### 5.3.3 响应数据

参数格式：application/json

参数说明：

| 参数名              | 类型   | 是否必须 | 备注                              |
| ------------------- | ------ | -------- | --------------------------------- |
| code                | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message             | string | 必须     | 提示信息                          |
| data                | object | 非必须   | 核心指标（DashboardOverviewVO）   |
| \|- registeredUsers | number | 非必须   | 累计有效注册用户数                |
| \|- dauRegistered   | number | 非必须   | 日活注册用户数                    |
| \|- dauGuest        | number | 非必须   | 日活游客数                        |
| \|- totalPlays      | number | 非必须   | 累计完成推演次数                  |
| \|- firstTryAccuracy| number | 非必须   | 全站首次准确率（0~1）             |
| timestamp           | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "registeredUsers": 120,
    "dauRegistered": 35,
    "dauGuest": 58,
    "totalPlays": 410,
    "firstTryAccuracy": 0.8245
  },
  "timestamp": 1734262200000
}
```

---

### 5.4 获取剧本完课漏斗

#### 5.4.1 基本信息

> 请求路径：/api/admin/dashboard/scripts
>
> 请求方式：GET
>
> 接口描述：统计各剧本进入（`START`）与通关（`ENDING`）去重人数及完课率

#### 5.4.2 请求参数

格式：Query 参数

参数说明：

| 参数名   | 类型   | 是否必须 | 备注                  |
| -------- | ------ | -------- | --------------------- |
| from     | string | 非必须   | 开始日期 `yyyy-MM-dd` |
| to       | string | 非必须   | 结束日期 `yyyy-MM-dd` |
| scriptId | string | 非必须   | 按指定剧本过滤        |

请求参数样例：

```text
/api/admin/dashboard/scripts?from=2026-12-01&to=2026-12-15
```

#### 5.4.3 响应数据

参数格式：application/json

参数说明：

| 参数名            | 类型      | 是否必须 | 备注                              |
| ----------------- | --------- | -------- | --------------------------------- |
| code              | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message           | string    | 必须     | 提示信息                          |
| data              | object[ ] | 非必须   | 剧本漏斗列表（ScriptFunnelVO）    |
| \|- scriptId      | string    | 非必须   | 剧本 ID                           |
| \|- scriptTitle   | string    | 非必须   | 剧本标题                          |
| \|- enteredUsers  | number    | 非必须   | 进入人数                          |
| \|- clearedUsers  | number    | 非必须   | 通关人数                          |
| \|- completionRate| number    | 非必须   | 完课率（0~1）                     |
| timestamp         | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": [
    {
      "scriptId": "3001",
      "scriptTitle": "半条被子",
      "enteredUsers": 100,
      "clearedUsers": 85,
      "completionRate": 0.85
    }
  ],
  "timestamp": 1734262200000
}
```

---

### 5.5 获取高频错题 TOP N

#### 5.5.1 基本信息

> 请求路径：/api/admin/dashboard/top-wrong
>
> 请求方式：GET
>
> 接口描述：按首次作答错误率降序返回高频错题节点（样本量 < 10 不参与排名）

#### 5.5.2 请求参数

格式：Query 参数

参数说明：

| 参数名 | 类型   | 是否必须 | 备注                  |
| ------ | ------ | -------- | --------------------- |
| from   | string | 非必须   | 开始日期 `yyyy-MM-dd` |
| to     | string | 非必须   | 结束日期 `yyyy-MM-dd` |
| limit  | number | 非必须   | 返回条数（默认 10）   |

请求参数样例：

```text
/api/admin/dashboard/top-wrong?limit=10
```

#### 5.5.3 响应数据

参数格式：application/json

参数说明：

| 参数名         | 类型      | 是否必须 | 备注                              |
| -------------- | --------- | -------- | --------------------------------- |
| code           | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message        | string    | 必须     | 提示信息                          |
| data           | object[ ] | 非必须   | 高频错题列表（TopWrongVO）        |
| \|- nodeId     | string    | 非必须   | 节点 ID                           |
| \|- scriptId   | string    | 非必须   | 所属剧本 ID                       |
| \|- scriptTitle| string    | 非必须   | 所属剧本标题                      |
| \|- errorRate  | number    | 非必须   | 首次错误率（0~1）                 |
| \|- sampleSize | number    | 非必须   | 首次作答样本量                    |
| timestamp      | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": [
    {
      "nodeId": "3103",
      "scriptId": "3001",
      "scriptTitle": "半条被子",
      "errorRate": 0.42,
      "sampleSize": 50
    }
  ],
  "timestamp": 1734262200000
}
```

---

### 5.6 读写星火奖励规则配置

#### 5.6.1 基本信息

> 请求路径：/api/admin/config/spark
>
> 请求方式：GET / PUT
>
> 接口描述：基于 Redis Hash 热读取或修改每日星火上限与节点首答奖励（修改时自动写审计日志）

#### 5.6.2 请求参数

格式：application/json（仅 `PUT` 请求时）

参数说明：

| 参数名           | 类型   | 是否必须 | 备注                           |
| ---------------- | ------ | -------- | ------------------------------ |
| dailySparkCap    | number | 必须     | 每日星火上限（10 ~ 10000）     |
| firstAnswerSpark | number | 必须     | 节点首次答对奖励（1 ~ 500）    |

请求参数样例：

```json
{
  "dailySparkCap": 200,
  "firstAnswerSpark": 10
}
```

#### 5.6.3 响应数据

参数格式：application/json

参数说明：

| 参数名             | 类型   | 是否必须 | 备注                              |
| ------------------ | ------ | -------- | --------------------------------- |
| code               | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message            | string | 必须     | 提示信息                          |
| data               | object | 非必须   | 星火规则配置对象                  |
| \|- dailySparkCap  | number | 非必须   | 每日星火上限                      |
| \|- firstAnswerSpark| number| 非必须   | 节点首答奖励                      |
| timestamp          | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "dailySparkCap": 200,
    "firstAnswerSpark": 10
  },
  "timestamp": 1734262200000
}
```

---

### 5.7 分页查询审计日志

#### 5.7.1 基本信息

> 请求路径：/api/admin/audit-logs
>
> 请求方式：GET
>
> 接口描述：分页检索后台只读操作审计日志（保留 180 天）

#### 5.7.2 请求参数

格式：Query 参数

参数说明：

| 参数名     | 类型   | 是否必须 | 备注                                       |
| ---------- | ------ | -------- | ------------------------------------------ |
| actionType | string | 非必须   | `CREATE`/`UPDATE`/`DELETE`/`IMPORT`/`PUBLISH`/`UNPUBLISH` |
| targetType | string | 非必须   | `CHAPTER`/`SCRIPT`/`NODE`/`ASSET`/`RELIC`/`CONFIG` |
| from       | string | 非必须   | 开始日期 `yyyy-MM-dd`                      |
| to         | string | 非必须   | 结束日期 `yyyy-MM-dd`                      |
| page       | number | 非必须   | 页码（默认 1）                             |
| size       | number | 非必须   | 每页条数（默认 20）                        |

请求参数样例：

```text
/api/admin/audit-logs?actionType=PUBLISH&page=1&size=20
```

#### 5.7.3 响应数据

参数格式：application/json

参数说明：

| 参数名           | 类型      | 是否必须 | 备注                              |
| ---------------- | --------- | -------- | --------------------------------- |
| code             | number    | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message          | string    | 必须     | 提示信息                          |
| data             | object    | 非必须   | 分页数据                          |
| \|- records      | object[ ] | 非必须   | 审计日志列表（SysAuditLog）       |
| \|- \|- logId    | string    | 非必须   | 日志 ID                           |
| \|- \|- adminUserId| string  | 非必须   | 操作管理员 ID                     |
| \|- \|- actionType| string   | 非必须   | 操作类型                          |
| \|- \|- targetType| string   | 非必须   | 对象类型                          |
| \|- \|- changeDetail| string | 非必须   | 变更摘要 JSON                     |
| \|- \|- clientIp | string    | 非必须   | 操作者 IP                         |
| \|- \|- createdAt| string    | 非必须   | 操作时间                          |
| \|- total        | number    | 非必须   | 总记录数                          |
| timestamp        | number    | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "records": [
      {
        "logId": "800001",
        "adminUserId": "1000000000000000001",
        "actionType": "PUBLISH",
        "targetType": "SCRIPT",
        "changeDetail": "{\"scriptId\":\"3001\"}",
        "clientIp": "127.0.0.1",
        "createdAt": "2026-12-15T19:30:00"
      }
    ],
    "total": 1
  },
  "timestamp": 1734262200000
}
```

---

### 5.8 服务健康检查

#### 5.8.1 基本信息

> 请求路径：/api/health
>
> 请求方式：GET
>
> 接口描述：公开健康检查探针，用于检查后端服务存活状态

#### 5.8.2 请求参数

无

#### 5.8.3 响应数据

参数格式：application/json

参数说明：

| 参数名    | 类型   | 是否必须 | 备注                              |
| --------- | ------ | -------- | --------------------------------- |
| code      | number | 必须     | 响应码，0 代表成功，非 0 代表失败 |
| message   | string | 必须     | 提示信息                          |
| data      | string | 非必须   | 状态文本 `UP`                     |
| timestamp | number | 必须     | 服务端毫秒时间戳                  |

响应数据样例：

```json
{
  "code": 0,
  "message": "ok",
  "data": "UP",
  "timestamp": 1734262200000
}
```
