/***************************2.1: ACK/NACK*****************/
/***** Feng Hong; 2015-12-09******************************/
package com.ouc.tcp.test;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.LinkedList;

import com.ouc.tcp.client.TCP_Receiver_ADT;
import com.ouc.tcp.client.ListenPacket_ADT;
import com.ouc.tcp.config.Constant;
import com.ouc.tcp.message.*;

public class TCP_Receiver_GBN extends TCP_Receiver_ADT {

	private TCP_PACKET ackPack;	//回复的ACK报文段
	int sequence=1;//用于记录当前期望接收数据的字节偏移量

	/*构造函数*/
	public TCP_Receiver_GBN() {
		super();	//调用超类构造函数（初始化 client/dataQueue/recvBuffer 等）
		// 启动监听线程（适配 ADT）
		new ListenPacket_ADT(this.client, this).start();
		// 手动初始化TCP头部、数据段、数据队列和网络参数
		this.tcpH = new TCP_HEADER();
		this.tcpS = new TCP_SEGMENT();
		this.dataQueue = new LinkedList<>();
		this.destinPort = Constant.LocalSenderPort;
	}

	@Override
	//接收到数据报：检查校验和，设置回复的ACK报文段
	public void rdt_recv(TCP_PACKET recvPack) {
		System.out.println("Receive packet seq: " + recvPack.getTcpH().getTh_seq() + ", expected seq: " + sequence);

		//检查校验码
		if(CheckSum.computeChkSum(recvPack) == recvPack.getTcpH().getTh_sum()) {
			System.out.println("Checksum correct");

			// GBN按序接收：只接受期望序号的包
			if(recvPack.getTcpH().getTh_seq() == sequence) {
				// 序号正确，接收数据
				System.out.println("Sequence correct, accepting packet");

				// 将接收到的正确有序的数据插入data队列，准备交付
				dataQueue.add(recvPack.getTcpS().getData());

				// 更新期望的字节偏移量（每个分组100字节）
				// 收到的分组覆盖字节区间 [sequence, sequence+100)，
				// 因此新的期望字节偏移量为 sequence + 100
				sequence += 100;

				// 立即发送ACK：确认号 = 期望的下一个字节位置
				int ackByteOffset = sequence;	// 已成功接收 [1, sequence) 的数据
				System.out.println("Sending immediate ACK for byte offset: " + ackByteOffset);
				sendAckForPacket(ackByteOffset, recvPack);

				//交付数据（每20组数据交付一次）
				if(dataQueue.size() == 20)
					deliver_data();
			} else {
				// GBN：收到乱序包，立即发送累积ACK
				// ACK确认号：当前期望字节sequence（表示已正确收到[1, sequence)）
				int ackByteOffset = sequence;
				System.out.println("Out-of-order packet, sending immediate ACK for seq: " + sequence + " (byte offset: " + ackByteOffset + ")");
				sendAckForPacket(ackByteOffset, recvPack);
			}
		} else {
			// 校验和错误，丢弃包，立即发送累积ACK
			// ACK确认号：当前期望字节sequence（表示已正确收到[1, sequence)）
			int ackByteOffset = sequence;
			System.out.println("Checksum error, discarding packet");
			System.out.println("Computed: "+CheckSum.computeChkSum(recvPack) + ", Received: "+recvPack.getTcpH().getTh_sum());
			sendAckForPacket(ackByteOffset, recvPack);
		}

		System.out.println();
	}

	@Override
	//交付数据（将数据写入文件）；不需要修改
	public void deliver_data() {
		//检查dataQueue，将数据写入文件
		File fw = new File("recvData.txt");
		BufferedWriter writer;

		try {
			writer = new BufferedWriter(new FileWriter(fw, true));

			//循环检查data队列中是否有新交付数据
			while(!dataQueue.isEmpty()) {
				int[] data = dataQueue.poll();

				//将数据写入文件
				for(int i = 0; i < data.length; i++) {
					writer.write(data[i] + "\n");
				}

				writer.flush();		//清空输出缓存
			}
			writer.close();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}
	}

	// 发送累计ACK（ackSeq 为字节偏移量），使用当前收到的数据包的源地址
	private void sendAckForPacket(int ackSeq, TCP_PACKET recvPack) {
		// 为ACK单独构造干净的头和空数据段，避免沿用历史数据导致校验和不一致
		TCP_HEADER ackHeader = new TCP_HEADER();
		// 修正端口：源端口=接收端(localPort)，目的端口=发送端(destinPort)
		ackHeader.setTh_sport((short) this.localPort);
		ackHeader.setTh_dport((short) this.destinPort);
		ackHeader.setTh_seq(0); // ACK不携带有效序号
		TCP_SEGMENT ackSegment = new TCP_SEGMENT();
		ackSegment.setData(new int[0]); // ACK不携带数据

		ackHeader.setTh_ack(ackSeq);
		ackPack = new TCP_PACKET(ackHeader, ackSegment, recvPack.getSourceAddr());
		ackHeader.setTh_sum(CheckSum.computeChkSum(ackPack));

		// 设置错误控制标志并发送
		ackHeader.setTh_eflag((byte)0); // eFlag=0，信道无错误
		client.send(ackPack);

		System.out.println("Sent cumulative ACK for byte offset: " + ackSeq);
	}

	@Override
	//回复ACK报文段
	public void reply(TCP_PACKET replyPack) {
		//设置错误控制标志
		tcpH.setTh_eflag((byte)0);	//eFlag=0，信道无错误

		//发送数据报
		client.send(replyPack);
	}

}
