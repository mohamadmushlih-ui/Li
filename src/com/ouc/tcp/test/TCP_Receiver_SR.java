/***************************2.1: ACK/NACK*****************/
/***** Feng Hong; 2015-12-09******************************/
package com.ouc.tcp.test;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.LinkedList;
import java.util.Queue;

import com.ouc.tcp.config.Constant;
import com.ouc.tcp.message.*;
import com.ouc.tcp.tool.TCP_TOOL;

// 继承TCP_Receiver以复用initTCP_Receiver启动收包监听线程
public class TCP_Receiver_SR extends TCP_Receiver {

	private TCP_PACKET ackPack;	//回复的ACK报文段
	int expectedSeqNum = 1; // 期望的字节偏移量
	private final int WINDOW_SIZE_BYTES = 800; // 接收窗口大小（字节）：8包 * 100字节/包
	private TCP_PACKET[] recvBuffer; // 接收缓冲区
	private boolean[] received; // 标记哪些包已收到

	/*构造函数*/
	public TCP_Receiver_SR() {
		super();	// 调用基类构造函数，内部已initTCP_Receiver并启动监听
		this.destinPort = Constant.LocalSenderPort;
		this.recvBuffer = new TCP_PACKET[100]; // 接收缓冲区
		this.received = new boolean[100]; // 接收状态数组
	}

	@Override
	//接收到数据报：检查校验和，设置回复的ACK报文段
	public void rdt_recv(TCP_PACKET recvPack) {
		int seqNum = recvPack.getTcpH().getTh_seq();
		System.out.println("Receive packet seq: " + seqNum + ", expected seq: " + expectedSeqNum);

		//检查校验码
		if(CheckSum.computeChkSum(recvPack) == recvPack.getTcpH().getTh_sum()) {
			System.out.println("Checksum correct");

			// SR协议：接收窗口内的任何包（包括乱序）
			if (seqNum >= expectedSeqNum && seqNum < expectedSeqNum + WINDOW_SIZE_BYTES) {
				// 在接收窗口内，缓存包（字节偏移量转换为包索引）
				int bufferIndex = ((seqNum - 1) / 100) % 100;
				if (!received[bufferIndex]) {
					recvBuffer[bufferIndex] = recvPack;
					received[bufferIndex] = true;
					System.out.println("Packet byte " + seqNum + " cached in buffer");
				}

				// 发送独立ACK给这个包（ACK号=seq+100，表示期望下一个字节）
				sendAckForPacket(seqNum + 100, recvPack);
				System.out.println("Sent ACK for byte offset: " + (seqNum + 100));

				// 检查是否有连续的包可以交付
				deliverInOrderPackets();
			} else if (seqNum < expectedSeqNum) {
				// 重复包，重新发送ACK
				sendAckForPacket(seqNum + 100, recvPack);
				System.out.println("Duplicate packet byte " + seqNum + ", resent ACK for: " + (seqNum + 100));
			}
			// 超出窗口的包被忽略
		} else {
			System.out.println("Checksum error, discarding packet");
			System.out.println("Computed: "+CheckSum.computeChkSum(recvPack) + ", Received: "+recvPack.getTcpH().getTh_sum());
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

	// 发送独立ACK（ackSeq 为序列号），使用当前收到的数据包的源地址
	private void sendAckForPacket(int ackSeq, TCP_PACKET recvPack) {
		// 生成ACK报文段
		tcpH.setTh_ack(ackSeq);
		ackPack = new TCP_PACKET(tcpH, tcpS, recvPack.getSourceAddr());
		tcpH.setTh_sum(CheckSum.computeChkSum(ackPack));

		// 设置错误控制标志 - ACK也需要经历相同的网络条件
		String flagStr = System.getProperty("tcp.error.flag", "7");
		byte flag = Byte.parseByte(flagStr);
		tcpH.setTh_eflag(flag);
		client.send(ackPack);

		System.out.println("Sent ACK for packet: " + ackSeq);
	}

	// 交付连续的包（SR协议）
	private void deliverInOrderPackets() {
		int bufferIndex = ((expectedSeqNum - 1) / 100) % 100; // 字节偏移量转包索引
		while (received[bufferIndex]) {
			TCP_PACKET packet = recvBuffer[bufferIndex];
			if (packet != null && packet.getTcpH().getTh_seq() == expectedSeqNum) {
				// 验证包的实际seq号与expectedSeqNum一致（防止模运算冲突）
				dataQueue.add(packet.getTcpS().getData());
				System.out.println("Delivered packet byte: " + expectedSeqNum);

				// 清理缓冲区
				recvBuffer[bufferIndex] = null;
				received[bufferIndex] = false;

				expectedSeqNum += 100; // 按字节偏移量递增

				// 每20组数据交付一次
				if (dataQueue.size() >= 20) {
					deliver_data();
				}
				
				// 更新下一个包的索引
				bufferIndex = ((expectedSeqNum - 1) / 100) % 100;
			} else {
				// 包不存在或seq号不匹配（模运算冲突），重置状态并停止
				received[bufferIndex] = false;
				break;
			}
		}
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
