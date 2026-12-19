import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

public class ChatClient {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        String host = "127.0.0.1";
        int port = 8888;
        System.out.print("请输入服务端IP（回车默认为127.0.0.1）");
        String inHost = sc.nextLine().trim();
        if (!inHost.isEmpty()) {
            host = inHost;
        }
        System.out.print("请输入服务端端口（回车默认为8888）");
        String inPort = sc.nextLine().trim();
        if (!inPort.isEmpty()) {
            try {
                int p = Integer.parseInt(inPort);
                if (p >= 1 && p <= 65535) {
                    port = p;
                } else {
                    System.out.println("端口超出范围(1~65535)，使用默认端口8888");
                }
            } catch (NumberFormatException e) {
                System.out.println("端口格式错误，使用默认端口8888");
            }
        }
        try (Socket socket = new Socket(host, port)) {
            // 使用 UTF-8 字符集，避免跨平台乱码
            PrintWriter writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), "UTF-8"), true);
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), "UTF-8"));
            while (true) {
                System.out.print("请输入昵称：");
                String nick = sc.nextLine().trim();
                if (nick.isEmpty()) {
                    System.out.println("昵称不能为空");
                    continue;
                }
                writer.println("NICK:" + nick);
                String reply = reader.readLine();
                if ("OK".equals(reply)) {
                    System.out.println("昵称注册成功，可以开始聊天了！（输入/quit退出）");
                    break;
                } else if ("NO".equals(reply)) {
                    System.out.println("昵称重复，请重新输入");
                } else {
                    // 服务端已关闭连接等情况，直接结束，避免死等
                    System.out.println("注册失败，连接已断开");
                    return;
                }
            }
            // 区分"自己退出"和"真正的异常断开"，避免误报。
            boolean[] quitting = {false};
            Thread receiveThread = new Thread(() -> {
                try {
                    String msg;
                    while ((msg = reader.readLine()) != null) {
                        System.out.println(msg);
                    }
                    if (!quitting[0]) {
                        System.out.println("【系统】与服务端的连接已断开，程序即将退出");
                        exitAfterDisconnect(socket);
                    }
                } catch (IOException e) {
                    // 只给出友好提示，不展示底层异常栈
                    if (!quitting[0]) {
                        System.out.println("【系统】连接异常断开，程序即将退出");
                        exitAfterDisconnect(socket);
                    }
                }
            });
            // 主线程结束时接收线程随之结束，不阻塞进程退出
            receiveThread.setDaemon(true);
            receiveThread.start();
            System.out.println("可以开始聊天了，输入 /quit 退出");
            while (true) {
                String text = sc.nextLine();
                // 拦截空消息
                if (text.isEmpty()) {
                    System.out.println("不能发送空消息");
                    continue;
                }
                if ("/quit".equals(text)) {
                //  先发送 /quit，服务端立即广播下线并清理，再本地关闭连接。
                    quitting[0] = true;
                    writer.println("/quit");
                    System.out.println("已退出聊天室");
                    break;
                }
                writer.println(text);
            }
        } catch (IOException e) {
            System.out.println("服务端连接失败，请确认服务端已启动且IP、端口正确");
        }
        // main 结束会立即关闭控制台，最后几行提示可能来不及显示，稍等片刻再退出
        try {
            Thread.sleep(300);
        } catch (InterruptedException ignored) {
        }
        System.exit(0);
    }
    //被动断开后的收尾：关闭 Socket 释放资源，稍等输出后结束进程。
    private static void exitAfterDisconnect(Socket socket) {
        try {
            socket.close();
        } catch (IOException ignored) {}
        try {
            Thread.sleep(300);
        } catch (InterruptedException ignored) {}
        System.exit(0);
    }
}
