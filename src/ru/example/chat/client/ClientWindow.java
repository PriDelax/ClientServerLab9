package ru.example.chat.client;

import ru.example.network.TCPConnection;
import ru.example.network.TCPConnectionListener;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

public class ClientWindow extends JFrame implements ActionListener, TCPConnectionListener {
    private static final String IP_ADDR = "localhost";
    private static final int PORT = 5849;
    private static final int WIDTH = 600;
    private static final int HEIGHT = 400;
    private final JTextArea log = new JTextArea();
    private final JTextField fieldNickname = new JTextField("Гость");
    private final JTextField fieldInput = new JTextField();
    private final JLabel onlineLabel = new JLabel("Онлайн: —");
    private TCPConnection connection;
    private String myNickname = "Гость";

    public static void main(String[] args) {
        SwingUtilities.invokeLater(ClientWindow::new);
    }

    private ClientWindow() {
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setSize(WIDTH, HEIGHT);
        setLocationRelativeTo(null);
        setAlwaysOnTop(true);
        setTitle("Чат с онлайн-пользователями");
        // Верхняя панель: никнейм + онлайн
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.add(new JLabel("Ник: "), BorderLayout.WEST);
        topPanel.add(fieldNickname, BorderLayout.CENTER);
        topPanel.add(onlineLabel, BorderLayout.EAST);
        add(topPanel, BorderLayout.NORTH);
        log.setEditable(false);
        log.setLineWrap(true);
        add(new JScrollPane(log), BorderLayout.CENTER);
        fieldInput.addActionListener(this);
        add(fieldInput, BorderLayout.SOUTH);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (connection != null) {
                    connection.sendString("/quit");
                    connection = null;
                }
            }
        });

        setVisible(true);
        try {
            connection = new TCPConnection(this, IP_ADDR, PORT);
        } catch (IOException e) {
            printMessage("Ошибка подключения: " + e);
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        sendMessage();
    }

    private void sendMessage() {
        String msg = fieldInput.getText().trim();
        if (msg.isEmpty()) return;
        fieldInput.setText("");
        // Обработка локальных команд
        if (msg.equals("/users")) {
            printMessage("Введите '/pm <ник> <сообщение>' для личного сообщения.", Color.BLUE);
            return;
        }
        if (connection != null) {
            connection.sendString(msg);
        }
    }

    @Override
    public void onConnectionReady(TCPConnection tcpConnection) {
        printMessage("Подключение установлено. Отправка ника", Color.GREEN);
        // Первое сообщение — наш ник
        myNickname = fieldNickname.getText().trim();
        if (myNickname.isEmpty()) myNickname = "Гость";
        connection.sendString(myNickname);
    }

    @Override
    public void onReceiveString(TCPConnection tcpConnection, String value) {
        if (value == null) return;
        // Специальное сообщение от сервера: список онлайн
        if (value.startsWith("@ONLINE_USERS:")) {
            String userList = value.substring(14);
            if (userList.isEmpty()) {
                onlineLabel.setText("Онлайн: —");
            } else {
                List<String> users = Arrays.asList(userList.split(","));
                onlineLabel.setText("Онлайн: " + users.size() + " (" + String.join(", ", users) + ")");
            }
            return;
        }
        // Обычное сообщение
        printMessage(value, null);
    }

    @Override
    public void onDisconnect(TCPConnection tcpConnection) {
        printMessage("Соединение закрыто", Color.RED);
    }

    @Override
    public void onException(TCPConnection tcpConnection, IOException e) {
        printMessage("Ошибка: " + e.getMessage(), Color.RED);
    }

    private synchronized void printMessage(String message, Color color) {
        SwingUtilities.invokeLater(() -> {
            if (color != null) {
                log.setForeground(color);
            }
            log.append(message + "\n");
            log.setCaretPosition(log.getDocument().getLength());
            if (color != null) {
                log.setForeground(Color.BLACK); // сброс
            }
        });
    }
    // Перегрузка для упрощения
    private void printMessage(String message) {
        printMessage(message, null);
    }
}