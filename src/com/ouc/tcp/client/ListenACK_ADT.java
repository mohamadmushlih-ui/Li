package com.ouc.tcp.client;

import com.ouc.tcp.message.TCP_PACKET;
import com.ouc.tcp.tool.TCP_TOOL;
import java.io.IOException;
import java.text.SimpleDateFormat;

public class ListenACK_ADT
extends Thread {
    private final Client listenedClient;
    private final TCP_Sender_ADT tcpSender;
    private long sysTimeMillis;
    private final SimpleDateFormat receiveTime;

    public ListenACK_ADT(Client client, TCP_Sender_ADT sender) {
        this.listenedClient = client;
        this.tcpSender = sender;
        this.receiveTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss:SSS z");
    }

    @Override
    public void run() {
        while (true) {
            try {
                this.listenedClient.socket.receive(this.listenedClient.receivePacket);
                this.sysTimeMillis = System.currentTimeMillis();
            }
            catch (IOException e) {
                e.printStackTrace();
            }
            TCP_PACKET recvPack = TCP_TOOL.getTCP_Packet(this.listenedClient.receivePacket);
            int[] recvData = recvPack.getTcpS().getData();
            System.out.println("-> " + this.receiveTime.format(this.sysTimeMillis));
            System.out.println("** TCP_Sender");
            System.out.println("   Receive packet from: [" + recvPack.getSourceAddr().getHostAddress() + ":" + recvPack.getTcpH().getTh_sport() + "]");
            System.out.print("   Packet data:");
            for (int datum : recvData) {
                System.out.print(" " + datum);
            }
            System.out.println();
            int packetType = TCP_TOOL.judgePacketType(recvPack);
            if (packetType == 3) {
                System.out.println("   PACKET_TYPE: ACK_" + recvPack.getTcpH().getTh_ack());
            } else {
                System.out.println("   PACKET_TYPE (unexpected at sender): " + packetType);
            }
            System.out.println("   th_sum(raw): " + recvPack.getTcpH().getTh_sum());
            System.out.println("   data length: " + recvData.length);
            this.tcpSender.recv(recvPack);
        }
    }
}

