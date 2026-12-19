import java.io.*;
import java.net.Socket;

public class ClientHandler extends Thread {
    private Socket socket;
    private String nickName;
    private PrintWriter writer;
    private BufferedReader reader;

    public ClientHandler(Socket socket) {
        this.socket = socket;
    }

    public String getNick() {
        return nickName;
    }

    public void send(String text) {
        writer.println(text);
    }

    @Override
    public void run() {
        try {
            String nick = null;
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            writer = new PrintWriter(socket.getOutputStream(), true);
            while (true) {
                String nickLine = reader.readLine();
                if (nickLine == null) return;
                if(nickLine.startsWith("NICK：")) {
                    nick = nickLine.substring(5);
                }
                if (ChatServer.nickExist(nick)) {
                    writer.println("NO");
                } else {
                    writer.println("OK");
                    nickName = nick;
                    break;
                }
            }
            ChatServer.addHandler(this);
            ChatServer.broadcast("【系统】欢迎 " + nickName + " 加入聊天室！", this);
            String line = reader.readLine();
            while (line != null) {
                if (line.equals("/quit")) break;
                ChatServer.broadcast("[" + nickName + "]" + line, this);
                line = reader.readLine();
            }
        } catch (IOException e) {
        } finally {
            if (nickName != null) {
                ChatServer.broadcast("【系统】" + nickName + " 已退出聊天室。", this);
                ChatServer.removeHandler(this);
            }
            try {
                socket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }
}
