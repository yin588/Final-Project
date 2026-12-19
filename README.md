# 控制台多人聊天室（Chatroom）

> 依据《回声实验室2026年秋季Java方向招新考核评定标准》**项目三**要求完成的 Java Socket 即时通讯程序。
> 本 README 既是项目说明，也是本次修改的问题清单与解决方法汇总，方便日后复习和答辩时讲解。

---

## 一、项目概览

| 项目 | 说明 |
| --- | --- |
| 类型 | 控制台即时通讯，服务端 + 客户端两个模块 |
| 技术 | Java Socket / 多线程 / 按行分隔纯文本协议 |
| 端口 | 默认 8888（客户端可输入其他 IP 与端口） |
| 源码位置 | `.idea/src/` 下的 `ChatServer.java`、`ClientHandler.java`、`ChatClient.java` |
| 编译环境 | JDK 21，UTF-8 编码 |

### 运行方式

```bash
# 1. 编译（在 .idea/src 目录下）
javac -encoding UTF-8 *.java

# 2. 先启动服务端
java ChatServer

# 3. 再启动任意个客户端（每个客户端一个终端窗口）
java ChatClient
```

- 服务端启动成功会输出：`聊天室服务器已启动，正在监听8888端口，等待连接...`
- 客户端会依次提示输入服务端 IP 和端口（直接回车使用默认 `127.0.0.1:8888`），然后输入昵称。
- 输入 `/quit` 退出聊天室。

---

## 二、整体架构

```
ChatClient ──TCP──► ChatServer（main 线程只负责 accept）
                        │
                        ├──► ClientHandler 线程 1（对应客户端 1）
                        ├──► ClientHandler 线程 2（对应客户端 2）
                        └──► ClientHandler 线程 N（对应客户端 N）

ChatServer.onlineUsers : List<ClientHandler>  ← 全局在线用户列表（昵称 + 输出通道）
ChatServer.broadcast() : synchronized，向除发送者外的所有在线用户发送
```
- `ChatClient` 内还有一个**接收线程**，负责不停读取服务端消息，实现“输入与接收同时进行”。

### 通信协议（按行分隔纯文本）

| 消息类型 | 格式 |
| --- | --- |
| 昵称提交 | `NICK:昵称` |
| 注册通过 | `OK` |
| 昵称重复 | `ERROR_NICK` |
| 普通消息 | 直接传输文本内容 |
| 用户消息广播 | `[昵称] 消息内容` |
| 系统广播 | `【系统】xxx` |

> ⚠️ 规范内部有矛盾：服务端功能节写广播格式为 `[昵称] 消息内容`，协议表写 `【昵称】消息`。
> 本项目按**服务端功能节**实现为 `[昵称] 消息内容`，在 `ClientHandler.java` 中有注释说明切换方法。
> 切换只需把 `ClientHandler.java` 中该行改成：`"【" + nickName + "】" + line`。

---

## 三、功能与代码位置

### 服务端（`ChatServer` + `ClientHandler`）

| 要求 | 实现 |
| --- | --- |
| 固定端口 8888 持续监听 | `ChatServer.main` 中 `new ServerSocket(8888)`，`while(true) accept()` |
| 每个客户端独立子线程 | `new ClientHandler(socket).start()` |
| 维护昵称 + 输出通道在线列表 | `static List<ClientHandler> onlineUsers` |
| 昵称唯一性校验，重复提示重输 | `ChatServer.tryRegister()`（原子完成判空 + 查重 + 加入），失败回 `ERROR_NICK` |
| 普通消息广播（除发送者外） | `ChatServer.broadcast(msg, this)` |
| 上线广播 | `【系统】欢迎 昵称 加入聊天室！` |
| 退出 / 异常断开广播 | `【系统】昵称 已退出聊天室。`（在 `finally` 中执行） |
| 单客户端异常不影响整体 | accept 异常循环内单独捕获；`ClientHandler` 的异常在自身线程内处理 |
| 离线后清理、关连接、结束线程 | `finally` 中 `removeHandler` + `socket.close()`，`run()` 返回即线程结束 |
| 运行日志 + 聊天消息日志 | `server.log`（运行日志）、`chat.log`（聊天消息日志），均带时间戳 |
| 不展示底层异常栈 | 异常详情只写日志，用户只看到友好提示 |

### 客户端（`ChatClient`）

| 要求 | 实现 |
| --- | --- |
| 输入 IP 和端口，有默认值 | 默认 `127.0.0.1:8888`，回车沿用默认 |
| 注册昵称，重复可重输 | 循环发送 `NICK:昵称`，收到 `ERROR_NICK` 后提示重新输入 |
| 发送文本，拦截空消息 | 空行提示“不能发送空消息” |
| `/quit` 主动退出 | 先发 `/quit` 通知服务端，再关闭 Socket |
| 独立接收线程，输入/接收并发 | `receiveThread` 持续 `readLine()` 并打印 |
| 退出或断开提示，关闭资源 | 主动退出 / 被动断开均提示并关闭 Socket；被动断开时结束进程 |

---

## 四、问题清单与解决方法（复习重点）

原代码存在一系列问题，下面是逐条整理。每条在源码中都有 `【问题N】` 注释，可以对照查看。

### 致命逻辑问题（原程序无法正常通信）

| 编号 | 问题 | 解决方法 |
| --- | --- | --- |
| 1 | 原客户端从**不发送**昵称，服务器阻塞在 `readLine`，双方死锁 | 按协议发送 `NICK:昵称` |
| 2 | 客户端注册流程先读一次又无条件 `readLine`，没有按“发送→读结果”的顺序 | 改为“读昵称 → 发送 → 读 `OK`/`ERROR_NICK`” |
| 3 | 接收线程 `while(msg != null){ print(msg); }` 不更新 `msg`，死循环刷屏 | 循环末尾补 `msg = reader.readLine()` |
| 4 | 聊天阶段只有本地 `println`，**从不发送**消息 | 发送时 `writer.println(text)` |
| 5 | 服务端消息循环同样不更新 `line`，无限广播同一条 | 循环末尾补 `line = reader.readLine()` |

> 💡 这 5 条是 Socket 编程最常见的坑：**读取循环一定要重新赋值**、**收发两端都必须在发送**。答辩时优先讲这几条。

### 协议不符

| 编号 | 问题 | 解决方法 |
| --- | --- | --- |
| 9 | 握手方向反了，且用全角冒号 `NICK：`，重复回 `NO` | 客户端发 `NICK:`，服务端回 `OK` / `ERROR_NICK` |
| 11 | 用户消息格式 `[昵称]内容` 缺空格 | 改为 `[昵称] 消息内容` |
| 14 | 退出广播文案不规范（缺“已”/空格） | 统一为 `【系统】昵称 已退出聊天室。` |

### 并发与安全性

| 编号 | 问题 | 解决方法 |
| --- | --- | --- |
| 4 | 查重（`nickExist`）与加入列表是两步非原子操作，两个客户端可能同名都成功 | 合并为 `synchronized tryRegister()`，一次锁内完成 |
| 7 | 多个线程同时调用 `send` 写同一通道 | `send` 方法加 `synchronized`，`writer` 判空 |
| 15/16 | 在线列表的读写在多线程中共享 | 所有访问在线列表的方法都加 `synchronized` |

### 边界与健壮性

| 编号 | 问题 | 解决方法 |
| --- | --- | --- |
| 5 | 空昵称可注册，导致广播格式异常 | 客户端和服务端都拦截 |
| 10 | 昵称含冒号/换行会破坏 `NICK:昵称` 协议 | 客户端和服务端都拒绝 |
| 8 | 未指定字符集，跨平台可能乱码 | 读写流统一使用 UTF-8 |
| 13 | 异常断开的 `catch` 为空，没有任何记录 | 异常详情写入运行日志 |
| 15 | 客户端端口 `parseInt` 未捕获异常、未校验范围 | 捕获 `NumberFormatException`，校验 1~65535 |
| 16 | `Socket` 在异常路径下可能泄漏 | 使用 try-with-resources |
| 17/19 | 主动退出时接收线程误报“连接断开”；被动断开后主线程卡在输入 | `quitting` 标记区分；被动断开后关闭 Socket 并结束进程 |
| 20 | `/quit` 只本地关闭，服务端要等 EOF 才清理 | 先发 `/quit`，服务端立即广播下线并清理 |
| 2 | 连接失败时直接展示 `e.getMessage()` 等底层信息 | 改为友好提示 |
| 1 | 原代码没有日志 | 运行日志与聊天消息日志分开记录 |

### 规范细节

| 编号 | 问题 | 解决方法 |
| --- | --- | --- |
| 6 | 方法名 `nickExist`（存在返回 true）易误解 | 改名并明确语义 |
| 16 | `main` 里未使用的 `Socket clientSocket` | 删除 |
| 20 | 日志未区分类型 | `server.log` + `chat.log` 两个文件 |

---

## 五、运行验证结果（联调实测）

| 测试场景 | 预期 | 结果 |
| --- | --- | --- |
| 重复昵称注册 | 提示重输，改用新昵称成功 | ✅ |
| 上下线广播 | 其他用户收到欢迎 / 已退出消息 | ✅ |
| 普通消息广播 | 除发送者外所有人收到 `[昵称] 消息` | ✅ |
| 空消息 | 提示拦截，不发送 | ✅ |
| 空昵称 / 含冒号昵称 | 被拒绝并提示 | ✅ |
| `/quit` 退出 | 服务端即时广播下线并清理 | ✅ |
| 强制断开服务端 | 客户端友好提示并自动退出，无残留进程 | ✅ |
| 日志 | `server.log` 仅运行事件，`chat.log` 仅聊天消息 | ✅ |

---

## 六、IntelliJ IDEA 配置避坑（重要）

### 现象
- 编辑 `ClientHandler` 时报：`'ChatServer' 中的 'tryRegister(ClientHandler, java.lang.String)' 无法应用于 '(ClientHandler, java.lang.String)'`
- 引用处报：`未知类: 'ClientHandler'`
- 而命令行 `javac *.java` 完全通过。

### 根因
目录里被生成了**多套嵌套的 IntelliJ 项目配置**：
- `D:/code/Chatroom/.idea/` ← 正确的项目根
- `D:/code/Chatroom/.idea/src/.idea/` ← 打开 `src` 目录后生成的次级项目
- `D:/code/Chatroom/.idea/.idea/` ← 打开 `.idea` 目录后生成的次级项目

在次级项目里，`ChatServer` 与 `ClientHandler` 被解析成来自不同模块的类型，于是出现“无法应用于”和“未知类”两种报错。

### 正确做法
1. File → **Close Project**
2. 只打开 **`D:/code/Chatroom`**（项目树根节点应显示为 `Chatroom`，其下有 `src`、`out` 等），**不要**打开 `.idea` 或 `.idea/src`
3. Project Structure → Project → SDK 选择 **JDK 21**
4. **File → Invalidate Caches → Invalidate and Restart**
5. Build → **Rebuild Project**

### 规约
- 源码目录应通过 Project Structure 的 **Sources（蓝色标记）** 设置，不要依赖把源码放在 `.idea/` 里面。
- **不要删除或修改** `.idea/Chatroom.iml`、`.idea/misc.xml` 中的内容根与源码根设置，否则同样会报“未知类”。
- `tryRegister` 和 `main` 的修饰符（`public static synchronized` / `public static`）不能改动，否则调用签名对不上。

### 更规范的做法（可选）
把源码从 `.idea/src/` 迁移到项目根下的 `com/chatroom/src`，再更新 `Chatroom.iml` 的源码根指向 `com/chatroom/src`，可以彻底避免这类配置错乱。

---

## 七、答辩要点速记

1. **线程模型**：服务端主线程只 `accept`，每个客户端一个 `ClientHandler` 线程；客户端另开接收线程，实现双向并发。
2. **共享状态**：在线列表 `onlineUsers` 被多个线程访问 → 所有操作方法 `synchronized`；`send` 也需同步。
3. **昵称唯一性**：判重和加入必须原子化（同一个 `synchronized` 方法内完成）。
4. **异常处理**：用户只看友好提示，异常详情进日志。
5. **资源释放**：`finally` 中广播下线、移出列表、关闭 Socket；客户端用 try-with-resources。
6. **协议设计**：按行分隔、`类型:内容` 格式，注意大小写、冒号、空格与编码。
