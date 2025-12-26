package ru.example.network;

import java.io.IOException;

public interface TCPConnectionListener {

    void onConnectionReady(ru.example.network.TCPConnection tcpConnection);

    void onReceiveString(ru.example.network.TCPConnection tcpConnection, String s);

    void onDisconnect(ru.example.network.TCPConnection tcpConnection);

    void onException(ru.example.network.TCPConnection tcpConnection, IOException e);

}
