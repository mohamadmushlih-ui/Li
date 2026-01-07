package com.ouc.tcp.client;

import com.ouc.tcp.message.TCP_PACKET;
import com.ouc.tcp.tool.TCP_TOOL;
import java.io.IOException;
import java.text.SimpleDateFormat;

public class ListenPacket_ADT extends Thread {
    private final Client listenedClient;
    private final com.ouc.tcp.client.TCP_Receiver_ADT tcpReceiver;
    private long sysTimeMillis;
    private final SimpleDateFormat receiveTime;

    public ListenPacket_ADT(Client client, com.ouc.tcp.client.TCP_Receiver_ADT receiver) {
        this.listenedClient = client;
        this.tcpReceiver = receiver;
        this.receiveTime = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss:SSS z");
    }

    @Override
    public void run() {
        while (true) {
            try {
                this.listenedClient.socket.receive(this.listenedClient.receivePacket);
                this.sysTimeMillis = System.currentTimeMillis();
            } catch (IOException e) {
                e.printStackTrace();
            }
            TCP_PACKET recvPack = TCP_TOOL.getTCP_Packet(this.listenedClient.receivePacket);
            int[] recvData = recvPack.getTcpS().getData();
            System.out.println("-> " + this.receiveTime.format(this.sysTimeMillis));
            System.out.println("** TCP_Receiver");
            System.out.println("   Receive packet from: [" + recvPack.getSourceAddr().getHostAddress() + ":" + recvPack.getTcpH().getTh_sport() + "]");
            System.out.print("   Packet data:");
            for (int datum : recvData) {
                System.out.print(" " + datum);
            }
            System.out.println();
            if (TCP_TOOL.judgePacketType(recvPack) != 2) {
                continue;
            }
            System.out.println("   PACKET_TYPE: DATA_SEQ_" + recvPack.getTcpH().getTh_seq());
            this.tcpReceiver.rdt_recv(recvPack);
        }
    }
}

