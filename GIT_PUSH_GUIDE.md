# 推送到 GitHub 操作指南

> 本文档供 AI 助手（或其他工具）在执行「提交并推送到 GitHub」任务时直接调用。
> 目标仓库：`https://github.com/ShuFengZ/LinkLoom.git`
> 默认分支：`main`
> 项目路径：`D:/AndroidStudioProjects/LinkLoom`
> 执行环境：Git Bash（POSIX sh 语法，不是 PowerShell）

---

## 0. 关键前置知识（必读，避免踩坑）

本项目历史上踩过以下坑，**必须**遵守：

1. **代理会让 HTTPS 推送失败，但本仓库已经配好绕过**：
   使用 Watt Toolkit 等 **Hosts 模式**加速时，Git 走 Windows schannel 会报
   `CRYPT_E_NO_REVOCATION_CHECK`——能连上 GitHub、证书链也有效，
   只是查不到「吊销状态」（OCSP/CRL 请求被加速链路阻断）。

   > **这不是证书不可信，装根证书没有用**。Hosts 模式只是改了域名解析，
   > TLS 仍是和 GitHub 真证书建立的，不存在自签证书。
   > 另外 `http.schannelCheckRevoke=false` 在 Git 2.55 上**不生效**（libcurl 已知问题，实测无效）。

   本仓库已配置**仓库级** `http.sslVerify=false`，所以直接 push 即可：
   ```bash
   git push
   ```
   代价：该仓库的 HTTPS 连接不再校验证书（传输本身仍加密），且只影响本仓库、不动全局配置。
   想恢复严格校验：
   ```bash
   git config --unset http.sslVerify
   ```

2. **没有代理时可能直接 502**：如果构建环境注入了形如 `http_proxy=127.0.0.1:3944` 的内部代理，
   访问 GitHub 会返回 `CONNECT tunnel failed, response 502`。
   这种情况需要用户先开启网络加速，再重试；通常表现为报错从 502 变成第 1 条的证书错误——
   **报错变了就说明网络通了**，继续按第 1 条处理。

3. **构建验证需要指定 JAVA_HOME**：系统 PATH 里没有 java，必须指向 Android Studio 自带的 JBR：
   ```bash
   export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
   ```

4. **推送前必须编译通过**：本项目的解析规则改动很容易漏掉分支（`when` 表达式是穷尽的，
   加枚举漏写会编译失败）。推送前至少跑一次：
   ```bash
   ./gradlew :app:assembleDebug :app:testDebugUnitTest
   ```
   测试覆盖了五个平台的解析逻辑，改 `ShareParser.kt` 后必跑。

5. **不要提交构建产物**：`.gitignore` 已排除 `build/`、`*.apk`、`*.aab`、`*.hprof`、
   `local.properties`、`.gradle/`、`.kotlin/`、`.workbuddy/`。
   `git add -A` 在本项目是安全的，但新增文件时仍要扫一眼 `git status`。

6. **远程可能已同步**：先查 `git status`。若显示 `## main...origin/main` 且无 ahead 标记，
   说明已推送，**不要重复提交**，直接告知用户。

7. **凭据由 Git Credential Manager 处理**（system 级已启用）。
   首次推送若弹窗要求登录，用浏览器授权即可；**不能用 GitHub 账号密码**，
   必须用 Personal Access Token（勾 `repo` 权限）。

---

## 1. 标准推送流程

### 步骤 1：检查状态

```bash
cd "D:/AndroidStudioProjects/LinkLoom" && git status -sb
```

处理分支情况：

- **`## main...origin/main`（无 ahead/behind）** → 工作区干净且已同步。再执行
  `git log --oneline -3` 确认，告知用户「已推送，无需重复操作」并结束。
- **有 ` M` / `??` 标记** → 继续步骤 2。
- **`## main...origin/main [ahead N]`** → 本地有未推送提交，跳到步骤 5（push）。

### 步骤 2：编译与测试验证

改动涉及 Kotlin 代码时，必须先验证：

```bash
cd "D:/AndroidStudioProjects/LinkLoom" && \
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" && \
./gradlew :app:assembleDebug :app:testDebugUnitTest 2>&1 | grep -E "^e:|FAILED|BUILD"
```

期望看到 `BUILD SUCCESSFUL`。若报 `^e:` 开头的编译错误，先修复，不要提交。

> 只改文档（`.md`）或 `.gitignore` 时，可跳过本步。

### 步骤 3：暂存本次改动

```bash
cd "D:/AndroidStudioProjects/LinkLoom" && git add -A && git status --short
```

确认暂存列表里**没有** `app/build/`、`*.apk`、`local.properties`。
如果出现了，说明 `.gitignore` 被误改，先恢复再继续。

### 步骤 4：提交

本项目使用 Conventional Commits 前缀，提交信息用中文正文：

```bash
cd "D:/AndroidStudioProjects/LinkLoom" && \
git commit -m "fix: 修复小红书标题残留 emoji" -m "- 改用 Char.isSurrogate 判断，避免正则代理对误伤全角标点
- 补充对应单元测试"
```

前缀约定：

| 前缀 | 用途 |
|---|---|
| `feat:` | 新增平台支持、新功能 |
| `fix:` | 解析规则修正、UI 缺陷 |
| `docs:` | README / 本文档 |
| `refactor:` | 结构调整，行为不变 |
| `chore:` | 依赖升级、构建配置 |

> 本环境（Git Bash）直接 `-m "中文"` 已验证不会乱码。
> 若某次出现乱码（如 `鍙`），改用：`git commit -F 提交信息临时文件`（文件用 Write 工具写，保证 UTF-8）。

### 步骤 5：推送

```bash
cd "D:/AndroidStudioProjects/LinkLoom" && git push
```

`http.sslVerify=false` 已写入本仓库配置（见配置备忘），无需再带 `-c` 参数。

如果 push 被拒（`! [rejected]` / non-fast-forward）：

```bash
git pull --rebase && git push
```

> 除非明确必要，**不要用 `git push --force`**。修正已推送的提交信息可用
> `git commit --amend` + `git push --force-with-lease`。

### 步骤 6：验证

```bash
cd "D:/AndroidStudioProjects/LinkLoom" && \
git log --oneline -2 && echo "---" && git status -sb | head -2
```

确认：
- 最新提交信息为**正确中文**（不是乱码）。
- 状态显示 `## main...origin/main`（无 ahead）。
- 输出给用户：提交哈希、提交信息、涉及文件、仓库链接。

---

## 2. 常见问题排查

| 现象 | 原因 | 解决 |
|---|---|---|
| `CONNECT tunnel failed, response 502` | 环境内置代理不放行 GitHub | 让用户开启 Watt Toolkit 加速后重试 |
| `CRYPT_E_NO_REVOCATION_CHECK (0x80092012)` | Hosts 加速导致查不到证书吊销状态 | 本仓库已配 `http.sslVerify=false`，直接 `git push` |
| 设了 `http.schannelCheckRevoke=false` 仍报吊销错误 | Git 2.55 / libcurl 该配置在 schannel 下不生效 | 放弃该方案，改用 `http.sslVerify=false` |
| 想装根证书解决 | Hosts 模式无自签证书，方向错了 | 不要装证书，改 `http.sslVerify=false` 或系统级关吊销检查 |
| `unable to get local issuer certificate (20)` | 切换 OpenSSL 后端后不认代理证书 | 回到 schannel，别用 `http.sslBackend=openssl` |
| `Could not connect to server` | 直连被墙，代理环境变量被清除 | 保留代理变量，或让用户开加速 |
| `could not read Username` | 无凭据且终端不可交互 | 让用户在 AS 里 Push，或配置 PAT |
| `^e: Unresolved reference 'Icons'`（仅 IDE 报） | AS 未完成 Gradle Sync | `File → Sync Project with Gradle Files`，CLI 编译通过即可忽略 |
| `^e: Unresolved reference 'java'` in build.gradle.kts | Kotlin DSL 里 `java` 被 Gradle extension 遮蔽 | 文件顶部 `import java.text.SimpleDateFormat` |
| 构建报 `cannot serialize Gradle script object references` | configuration cache + `doLast` 闭包捕获脚本对象 | 改用独立 `DefaultTask` 子类 |
| `local.properties` 出现在待提交列表 | `.gitignore` 被改动 | `git rm --cached local.properties`，并恢复忽略规则 |
| 工作区干净但用户要求推送 | 已推送 | `git log --oneline -3` 确认后告知无需操作 |
| 提交信息乱码 | 终端编码问题 | 用 Write 工具写临时文件 + `git commit -F` |

---

## 3. 一次性模板（复制即用）

```bash
# 1. 状态检查
cd "D:/AndroidStudioProjects/LinkLoom" && git status -sb

# 2. 编译 + 测试（改了 Kotlin 才需要）
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
./gradlew :app:assembleDebug :app:testDebugUnitTest 2>&1 | grep -E "^e:|FAILED|BUILD"

# 3. 暂存
git add -A && git status --short

# 4. 提交
git commit -m "<prefix>: <简述>" -m "- <改动点>"

# 5. 推送（已配置 sslVerify=false，直接推）
git push

# 6. 验证
git log --oneline -1 && git status -sb | head -2
```

---

## 4. 项目 git 配置备忘

- 全局用户名：`ShuFengZ`，邮箱：`506600951@qq.com`
- 远程：`origin` = `https://github.com/ShuFengZ/LinkLoom.git`
- 本地分支 `main` 跟踪 `origin/main`
- 凭据助手：`manager`（Git Credential Manager，system 级）
- **本仓库专属配置：`http.sslVerify=false`**（仅本仓库，因 Watt Toolkit 加速导致吊销检查失败）
- 网络加速：Watt Toolkit，Hosts 代理模式，加速「Github 网站 (Git Push)」
- `.gitignore` 忽略：`build/`、`.gradle/`、`.kotlin/`、`.workbuddy/`、`local.properties`、
  `*.apk`、`*.aab`、`*.hprof`、`.idea/workspace.xml` 等个人配置
- 仓库跟踪内容：`app/` 源码与资源、`gradle/` 版本目录与 wrapper、`*.gradle.kts`、
  `.gitignore`、`README.md`、`GIT_PUSH_GUIDE.md`
- 构建产物（含带时间戳的 APK 副本）全部在 `app/build/outputs/apk/debug/`，**不入库**
- `README.md` 中维护五个平台的分享文案解析规则；新增平台时同步更新该章节
