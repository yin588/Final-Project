import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.Scanner;

import static java.lang.Integer.parseInt;

public class ChatClient {
    public static void main(String[] args) {
        Scanner sc = new Scanner(System.in);
        String host = "127.0.0.1";
        int port = 8888;
        System.out.print("请输入服务端IP（回车默认为127.0.0.1）");
        String inHost = sc.nextLine();
        if (!inHost.isEmpty()) {
            host = inHost;
        }
        System.out.print("请输入服务端端口（回车默认为8888）");
        String inPort = sc.nextLine();
        if (!inPort.isEmpty()) {
            port = Integer.parseInt(inPort);
        }
        try {
            Socket socket = new Socket(host, port);
            PrintWriter writer = new PrintWriter(socket.getOutputStream(), true);
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            while (true) {
                System.out.println("请输入昵称：");
                String nick = sc.nextLine();
                writer.println("NICK：" + nick);
                writer.flush();
                String next = reader.readLine();
                if ("OK".equals(next)) {
                    System.out.println("昵称注册成功，可以开始聊天了！（输出/quit可退出");
                    break;
                } else if ("NO".equals(next)) {
                    System.out.println("昵称重复，请重新输入");
                }
            }
        new Thread(() -> {
            try {
                String msg = reader.readLine();
                while (msg != null) {
                    System.out.println(msg);
                    msg = reader.readLine();
                }
            } catch (IOException e) {
                System.out.println("连接断开");
            }
        }).start();
        while (true) {
            String nextText = sc.nextLine();
            if (nextText.isEmpty()) {
                System.out.println("不能发送空消息");
                continue;
            }
            if ("/quit".equals(nextText)) {
                socket.close();
                break;
            }
            writer.println(nextText);
            writer.flush();
        }
    } catch(
    IOException e)

    {
        System.out.println("服务端连接失败" + e.getMessage());
    }
}
}
