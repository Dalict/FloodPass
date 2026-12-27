# FloodPass Wiki

[English](https://github.com/Dalict/FloodPass/blob/main/WIKI.md) | 简体中文

## 简介

FloodPass 是 AuthMe 的基岩版免密登录附属插件。通过 Geyser + Floodgate 进服的基岩玩家已经用 Xbox 账号完成验证，FloodPass 让他们不再输入 AuthMe 密码：

- 已注册的基岩玩家进服后自动登录
- 首次进服的基岩玩家自动注册（随机密码）并登录
- Java 玩家完全不受影响，仍按 AuthMe 原流程登录/注册

| 组件 | 要求 |
|---|---|
| 服务端 | Spigot / Paper / Purpur / Folia 1.13+，Java 8 及以上 |
| AuthMe | 5.2+，官方 AuthMeReloaded（5.x / 6.x） |
| Floodgate | 2.x |
| PacketEvents | 可选；开启正版验证同名防护时需要 |

FloodPass 不是代理插件，装在运行 AuthMe 的后端服务器上。

---

## 安装

1. 安装并配置好 **Geyser** 与 **Floodgate**（2.x），确保基岩玩家可以进服
2. 安装 **AuthMe**（AuthMeReloaded，5.2+），按 Java 玩家的需要正常配置
3. 把 `FloodPass-x.x.x.jar` 放进 `plugins/`，重启服务器

用一个基岩账号验证：首次进服应提示“自动注册并登录成功”，再次进服提示“自动登录成功”。

> 如果你用的是内置基岩自动登录的 AuthMe 分支：分支功能默认关闭时，FloodPass 可以正常使用并带来免注册收益；如果开启分支自带的功能，不要再叠加 FloodPass。

---

## 代理网络（Velocity / BungeeCord）

FloodPass 不是代理插件。别放进 Velocity 或 BungeeCord 的 plugins 文件夹，放进去也不会加载。它跟着 AuthMe 走：**AuthMe 在哪台后端，它就装哪台后端。**

| 组件 | 代理端 | 后端（跑 AuthMe 的服务器） |
|---|---|---|
| Geyser | 装 | 不装 |
| Floodgate | 装 | **也要装**（key.pem 和代理端同一把） |
| AuthMe | 不装 | 装 |
| FloodPass | 不装 | 装 |

**为什么后端也要 Floodgate**：代理端的 Floodgate 只负责转发基岩身份；后端插件要认出“这是基岩玩家”，靠的是后端自己那份 Floodgate。只在前端装 Floodgate，后端插件认不出基岩玩家。

**key.pem**：把代理端 Floodgate 的 `key.pem` 复制一份，放进每个后端 Floodgate 的文件夹，两边文件必须完全一致。

另外两件事：

- Velocity 开 modern forwarding，后端 Paper 的 `forwarding-secret` 要和它对上；BungeeCord 在后端 `spigot.yml` 里开 `bungeecord: true`（ip-forward）
- 使用 AuthMe 的 `/premium` 时，代理端要装官方配套（Velocity 装 `authme-velocity`，BungeeCord 装 `authme-bungee`），后端 AuthMe 配 `Hooks.bungeecord: true` 和同一个 `proxySharedSecret`

装完用基岩客户端连 Geyser 的端口（默认 UDP 19132），进服一秒左右看到自动登录提示就成功了。

---

## 命令与权限

| 命令 | 权限 | 说明 |
|---|---|---|
| `/floodpass` | `floodpass.admin`（默认 OP） | 查看状态（启用、延迟、自动注册） |
| `/floodpass reload` | `floodpass.admin` | 重载配置与语言文件，并补齐缺失的文件、选项和消息键 |

别名：`/fpass`

---

## 配置

配置文件：`plugins/FloodPass/config.yml`

| 选项 | 默认值 | 说明 |
|---|---|---|
| `language` | `en` | 使用 `lang/messages_<语言>.yml`；内置 17 种语言，自定义文件同样有效 |
| `enabled` | `true` | 自动登录总开关 |
| `login-delay-ticks` | `20` | 进服后等待多少 tick 再登录；建议不低于 10 |
| `auto-register.enabled` | `true` | 自动注册首次进服的基岩玩家 |
| `auto-register.password-length` | `32` | 随机注册密码长度（8-64） |
| `bypass-nickname-check` | `true` | 基岩玩家的前缀名不被 AuthMe 名字规则误踢 |
| `premium-conflict-guard` | `true` | 正版验证同名防护（需 PacketEvents） |
| `bypass-prejoin-dialog` | `true` | 自动放行 AuthMe 的 preJoin 对话框 |
| `debug` | `false` | 控制台记录每次登录决策 |
| `config-version` | `3` | 内部结构版本，不要手动修改 |

### 消息与语言文件

- 位置：`plugins/FloodPass/lang/messages_<语言>.yml`
- 想加新语言：复制一份内置文件改名（如 `messages_zh_tw.yml`），把 `language` 改成对应值即可
- 想改提示：直接改对应键的值；占位符（如 `{name}`、`{uuid}`）和颜色代码（`&`）的用法写在键上方的注释里
- 想关闭某条消息：把键设为空字符串。删除键没有用，自愈会把删掉的键补回来
- 缺失的键会自动用内置同语言或英文补上，所以只改一部分也能正常工作
- 基岩玩家被放行时，控制台会输出一行通知（玩家名、UUID、登录还是注册）；不想看就把 `console-login` / `console-register` 置空

### 配置自愈

启动或 `/floodpass reload` 时，插件会把 jar 里的默认文件和磁盘文件对比：

- `config.yml` 缺少新键 / 版本旧 / 类型不对：先备份（`config.yml.backup-时间戳`），再把旧值迁移进新结构，保留内置注释
- `config.yml` 语法损坏：备份为 `config.yml.broken-时间戳`，重置默认
- 语言文件缺键：把缺失的键连同注释补进原位置，你改过的译文不动
- 自定义语言（非内置 17 种）没有模板可对照，不会自动补键，靠英文回退工作

服主手动加的注释在迁移时只保留在备份里，因为回写使用的是内置模板的注释。

---

## 使用场景

### 开启 AuthMe 的 preJoin 对话框

如果你在 AuthMe 6.x 里开启了 `settings.registration.dialog.preJoin.enable`，基岩玩家会被 AuthMe 的密码对话框挡住。保持 `bypass-prejoin-dialog: true`，FloodPass 会让已验证的基岩玩家跳过这个对话框：

- 已注册玩家直接自动登录
- 未注册玩家正常进服，由 FloodPass 自动注册
- Java 玩家的对话框照常显示，不受影响

需要 AuthMe 6.x；AuthMe 5.x 没有这个对话框，该选项不生效。

### 使用正版验证（/premium）

AuthMe 6.x 的正版验证需要 PacketEvents。开启后，如果某个基岩玩家的 gamertag 和已登记的正版 Java 账号同名，AuthMe 会向基岩客户端发起它无法完成的验证，导致进不去。

保持 `premium-conflict-guard: true` 并安装 PacketEvents，FloodPass 会让同名基岩玩家正常进服，Java 正版账号的免密登录不受影响。没装 PacketEvents 时该防护不生效，插件其余功能照常。

### 使用 AuthMe 分支

- 分支自带的基岩自动登录保持关闭：FloodPass 正常工作，并提供自动注册
- 分支自带功能已开启：不要再叠加 FloodPass，避免两套逻辑重复处理

### 修改 Floodgate 前缀

基岩账号以带前缀的名字存储（默认 `.Steve`）。**日后修改 Floodgate 的 `username-prefix` 会破坏已有账号的名字映射**：要么迁移 AuthMe 数据，要么让玩家用随机密码重新注册。能不改就不改。

---

## 安全说明

- 免密登录只对通过 Floodgate / Xbox Live 验证的基岩玩家开放
- Java 玩家仍然走 AuthMe 的密码流程，名字规则对他们原样生效
- 保护好 Floodgate 的 `key.pem`，不要外泄；Geyser 的 `validate-bedrock-login` 保持 `true`

---

## 已知限制

- 基岩账号以带 Floodgate 前缀的名字存储（默认 `.Steve`）。修改前缀会破坏已有账号映射，需要迁移 AuthMe 数据或让玩家重新注册
- `bypass-nickname-check` 依靠 AuthMe 语言文件里的名字错误提示来识别拒绝；识别失败时控制台会给出实际踢出文本和修复建议
- 正版验证同名防护要求前缀里至少有一个字母/数字/下划线以外的字符——默认前缀 `.` 满足。前缀纯由字母、数字、下划线组成（如 `BR_`）或为空时，同名场景不受保护；自动登录、注册和名字绕过不受影响
- AuthMe 的昵称长度上限（`maxNicknameLength`）不在名字绕过范围内。带前缀的基岩名会比 gamertag 多出前缀长度；如果超过 AuthMe 的上限，玩家仍会被踢。把 AuthMe 的 `maxNicknameLength` 调大，或缩短 Floodgate 前缀
- 自动登录会绕过该基岩账号的 AuthMe 两步验证。对 Xbox 已验证身份而言这是预期行为
- 在 AuthMe 6.x 上，基岩玩家可能看到**进服后**的登录弹窗一闪而过；**进服前**的 preJoin 对话框已自动跳过
- preJoin 放行依赖 AuthMe 6.x；AuthMe 5.x 上该选项不生效
- 配置自愈保留的是内置模板注释；服主手动添加的注释只在备份里
- 会话恢复、跨服与 BungeeCord 消息不受影响；AuthMe 已通过会话登录时 FloodPass 保持静默
- AuthMe 的 `/premium` 面向 Java 正版账号，普通基岩玩家使用会被安全拒绝；基岩玩家也不需要它

---

## 故障排查

| 现象 | 原因 | 处理 |
|---|---|---|
| 插件加载失败，`NoClassDefFoundError: ...packetevents...` | 1.0.2 及更早版本把 PacketEvents 当成加载期依赖 | 升级到 1.0.3+ |
| 基岩玩家被踢“用户名不符合标准” | AuthMe 名字规则拒绝了前缀名，绕过没有生效 | 升级到 1.0.3+；开 `debug` 看是否有识别警告 |
| 基岩玩家卡在密码框，约 2-5 分钟后“登录超时” | AuthMe 的 preJoin 对话框挡住了进服 | 升级到 1.0.4+，保持 `bypass-prejoin-dialog: true` |
| LuckPerms 报 `Player connection was re-allowed` 并踢人 | 旧版本恢复连接的时机不对 | 升级到 1.0.3+ |
| 玩家能进服，但看不到 FloodPass 的自动登录提示 | AuthMe 的会话功能先登录了玩家 | 正常现象；`debug: true` 会看到 `already authenticated, skipping` |
| Geyser 日志说“尝试以 Java 版玩家身份登录” | 同名防护没有生效（PacketEvents 未安装或防护关闭） | 安装 PacketEvents，并保持 `premium-conflict-guard: true` |
| 后端完全没有 Floodgate 前缀名 | Geyser 没有发送 Floodgate 身份 | 检查 Geyser 的 `java.auth-type: floodgate`、`validate-bedrock-login: true`、`key.pem` 和后端 Floodgate |
| Windows 下 `nogui` 控制台没有任何输出 | 从非控制台宿主启动，stdin 句柄无效 | 去掉 `nogui`，或在资源管理器里双击启动脚本 |
| 升级后配置注释消失 | 1.0.4 之前用 Bukkit 的 YAML 保存重写文件 | 升级到 1.0.4+；旧注释在备份里 |
| 后台看不到基岩放行通知 | 对应消息键被置空，或语言文件缺失走了回退 | 检查 `console-login` / `console-register` 是否为空；看启动日志的“Loaded messages”行 |
| 启动时报 `Required dependency ... is unavailable` | Floodgate 或 AuthMe 未安装，或已安装但启用失败 | 查看对应插件的启动日志并修复其错误；FloodPass 在依赖真正启用后随下次重启恢复 |

常用检查：

```bash
# FloodPass 启动状态
grep -i floodpass logs/latest.log

# 基岩玩家是否被 Floodgate 识别
grep "Floodgate 玩家" logs/latest.log

# AuthMe 实际登录了谁
grep "\[AuthMe\].*logged in" logs/latest.log

# AuthMe 当前的名字规则
grep allowedNicknameCharacters plugins/AuthMe/config.yml

# AuthMe 的名字错误提示模板
grep -A1 characters_in_name plugins/AuthMe/messages/messages_*.yml
```

---

## 构建

```bash
mvn package
```

产物在 `target/FloodPass-<版本>.jar`。编译目标是 Java 8，可在 Java 8 及以上的服务端运行。

---

## 许可证与反馈

MIT License。

- 源码与问题反馈：https://github.com/Dalict/FloodPass
- Issues：https://github.com/Dalict/FloodPass/issues

---
