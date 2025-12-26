package ru.example.chat.server;

import ru.example.network.TCPConnection;
import ru.example.network.TCPConnectionListener;
import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ServerWindow extends JFrame implements TCPConnectionListener {
    private static final int PORT = 5849;
    private static final int WIDTH = 600;
    private static final int HEIGHT = 400;
    // Клиент = TCPConnection + ник
    private static class Client {
        final TCPConnection connection;
        String nickname;
        Client(TCPConnection connection, String nickname) {
            this.connection = connection;
            this.nickname = nickname;
        }
    }
    private final Map<TCPConnection, Client> clients = new ConcurrentHashMap<>();
    private final JTextArea log = new JTextArea();

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ServerWindow());
    }

    private ServerWindow() {
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setSize(WIDTH, HEIGHT);
        setLocationRelativeTo(null);
        setTitle("Сервер");
        log.setEditable(false);
        log.setLineWrap(true);
        add(new JScrollPane(log), BorderLayout.CENTER);
        setVisible(true);
        startServer();
    }

    private void startServer() {
        new Thread(() -> {
            try (ServerSocket serverSocket = new ServerSocket(PORT)) {
                printMessage("Сервер запущен на порту " + PORT);
                while (true) {
                    Socket socket = serverSocket.accept();
                    printMessage("Клиент подключился: " + socket.getInetAddress());
                    new TCPConnection(this, socket);
                }
            } catch (IOException e) {
                printMessage("Ошибка сервера: " + e.getMessage());
            }
        }).start();
    }

    private void printMessage(String message) {
        SwingUtilities.invokeLater(() -> {
            log.append(message + "\n");
            log.setCaretPosition(log.getDocument().getLength());
        });
    }

    private Client findClientByNickname(String nickname) {
        return clients.values().stream()
                .filter(c -> c.nickname.equals(nickname))
                .findFirst()
                .orElse(null);
    }
    // Получить список ников
    private String getOnlineUsersList() {
        return String.join(",", clients.values().stream()
                .map(c -> c.nickname)
                .sorted()
                .toArray(String[]::new));
    }
    // Отправить список онлайн пользователей всем клиентам
    private void broadcastOnlineUsers() {
        String userList = "@ONLINE_USERS:" + getOnlineUsersList();
        for (Client client : clients.values()) {
            client.connection.sendString(userList);
        }
    }
    // Отправить сообщение всем, кроме отправителя
    private void broadcastMessage(String message, TCPConnection sender) {
        for (Client client : clients.values()) {
            if (client.connection != sender) {
                client.connection.sendString(message);
            }
        }
    }
    @Override
    public void onConnectionReady(TCPConnection tcpConnection) {
        // По умолчанию — Гость, пока клиент не отправит свой ник
        clients.put(tcpConnection, new Client(tcpConnection, "Гость"));
        printMessage("Соединение готово: " + tcpConnection);
        broadcastOnlineUsers();
    }

    @Override
    public void onReceiveString(TCPConnection tcpConnection, String value) {
        if (value == null || value.isEmpty()) return;
        Client client = clients.get(tcpConnection);
        if (client == null) return;
        printMessage("[" + client.nickname + "] " + value);
        // Первое сообщение клиента — его ник
        if (client.nickname.equals("Гость")) {
            client.nickname = value.trim().isEmpty() ? "Гость" : value.trim();
            printMessage("Ник изменён на: " + client.nickname);
            broadcastOnlineUsers();
            return;
        }
        // Обработка команд
        if (value.startsWith("/pm ")) {
            String commandBody = value.substring(4); // всё после "/pm "
            String targetNick;
            String privateMsg;
            if (commandBody.startsWith("\"")) {
                int closeQuote = commandBody.indexOf("\"", 1);
                if (closeQuote == -1) {
                    tcpConnection.sendString("Ошибка: незакрытая кавычка. Используйте: /pm \"Ник с пробелом\" сообщение");
                    return;
                }
                targetNick = commandBody.substring(1, closeQuote).trim();
                privateMsg = commandBody.substring(closeQuote + 1).trim();
                if (privateMsg.isEmpty()) {
                    tcpConnection.sendString("Использование: /pm \"ник\" сообщение");
                    return;
                }
            } else {
                // Старый способ: без кавычек (для совместимости)
                String[] parts = commandBody.split(" ", 2);
                if (parts.length < 2) {
                    tcpConnection.sendString("Использование: /pm <ник> <сообщение> или /pm \"ник с пробелом\" сообщение");
                    return;
                }
                targetNick = parts[0];
                privateMsg = parts[1];
            }
            // Далее — обычная логика
            Client target = findClientByNickname(targetNick);
            if (target != null) {
                target.connection.sendString("[ЛС от " + client.nickname + "] " + privateMsg);
                tcpConnection.sendString("[ЛС → " + targetNick + "] " + privateMsg);
            } else {
                tcpConnection.sendString("Пользователь '" + targetNick + "' не в сети.");
            }
            return;
        }
    }

    @Override
    public void onDisconnect(TCPConnection tcpConnection) {
        Client client = clients.remove(tcpConnection);
        if (client != null) {
            printMessage("Клиент отключён: " + client.nickname);
            broadcastOnlineUsers();
        }
    }

    @Override
    public void onException(TCPConnection tcpConnection, IOException e) {
        printMessage("Ошибка: " + e.getMessage());
        clients.remove(tcpConnection);
        broadcastOnlineUsers();
    }
}