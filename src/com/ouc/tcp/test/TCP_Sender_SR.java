/***************************2.1: ACK/NACK
**************************** Feng Hong; 2015-12-09*/

package com.ouc.tcp.test;

import com.ouc.tcp.client.UDT_RetransTask;
import com.ouc.tcp.client.UDT_Timer;
import com.ouc.tcp.message.*;
import com.ouc.tcp.tool.TCP_TOOL;

// 继承TCP_Sender以复用initTCP_Sender启动ACK监听线程
public class TCP_Sender_SR extends TCP_Sender {

	private TCP_PACKET tcpPack;	//待发送的TCP数据报
	private volatile int flag = 0;
	private UDT_Timer timer;	// 计时器
	private TCP_PACKET lastPacket; // 缓存的上一个包，用于重传

	// SR协议变量 - 基于字节偏移量
	private int base = 1;		// 窗口起点：最早未确认数据的字节偏移量
	private int nextSeqNum = 1;	// 下一个要发送数据的字节偏移量
	private final int WINDOW_SIZE_BYTES = 800;	// 窗口大小（字节）：8包 * 100字节/包
	private TCP_PACKET[] sendBuffer; // 发送缓冲区，存储已发送但未确认的包
	private boolean[] acked; // ACK状态数组，标记哪些包已确认

	// 自定义重传任务类
	private class SR_RetransTask extends java.util.TimerTask {
		private TCP_Sender_SR sender;

		public SR_RetransTask(TCP_Sender_SR sender) {
			this.sender = sender;
		}

		@Override
		public void run() {
			sender.retransmitUnackedPackets();
		}
	}

	/*构造函数*/
	public TCP_Sender_SR() {
		super();	// 调用基类构造函数，内部已initTCP_Sender并启动ACK监听
		this.timer = new UDT_Timer();	// 独立计时器
		this.sendBuffer = new TCP_PACKET[100]; // 发送缓冲区
		this.acked = new boolean[100]; // ACK状态数组
	}

	@Override
	//可靠发送（应用层调用）：封装应用层数据，产生TCP数据报；需要修改
	public void rdt_send(int dataIndex, int[] appData) {

		// SR协议：检查窗口是否已满
		if (nextSeqNum >= base + WINDOW_SIZE_BYTES) {
			System.out.println("Window full, waiting for ACK...");
			// 窗口已满，等待ACK释放空间
			while (nextSeqNum >= base + WINDOW_SIZE_BYTES) {
				try {
					Thread.sleep(1);
				} catch (InterruptedException e) {
					e.printStackTrace();
				}
			}
		}

		//生成TCP数据报（设置序号和数据字段）
		int seqNum = nextSeqNum; // 使用连续的序列号
		
		// 克隆 tcpH 和 tcpS，避免共享对象导致后续修改影响已存储的包
		try {
			TCP_HEADER clonedH = tcpH.clone();
			TCP_SEGMENT clonedS = tcpS.clone();
			clonedH.setTh_seq(seqNum);
			clonedS.setData(appData);
			tcpPack = new TCP_PACKET(clonedH, clonedS, destinAddr);

		//计算校验和
			clonedH.setTh_sum(CheckSum.computeChkSum(tcpPack));
			tcpPack.setTcpH(clonedH);
		} catch (CloneNotSupportedException e) {
			e.printStackTrace();
			return; // 克隆失败，不发送
		}

		// 将包存入发送缓冲区（字节偏移量转换为包索引）
		int packetIndex = (seqNum - 1) / 100; // 字节偏移量转包索引：(offset-1)/100
		sendBuffer[packetIndex % 100] = tcpPack; // 使用模运算避免数组越界
		acked[packetIndex % 100] = false; // 标记为未确认

		//发送TCP数据报
		udt_send(tcpPack);
		System.out.println("Sent packet with seq: " + seqNum);

		// 为每个未确认的包启动独立计时器（简化实现：使用单个计时器）
		if (base == nextSeqNum) {
			timer.cancel();
			timer = new UDT_Timer();
			timer.schedule(new SR_RetransTask(this), 3000);
		}

		nextSeqNum += 100; // 按字节偏移量递增（每个包100字节）
	}

	@Override
	//不可靠发送：将打包好的TCP数据报通过不可靠传输信道发送；仅需修改错误标志
	public void udt_send(TCP_PACKET stcpPack) {
		//设置错误控制标志 - 从系统属性读取，默认7（全难度测试）
		String flagStr = System.getProperty("tcp.error.flag", "7");
		byte flag = Byte.parseByte(flagStr);
		tcpH.setTh_eflag(flag);
		//System.out.println("to send: "+stcpPack.getTcpH().getTh_seq());
		//发送数据报
		client.send(stcpPack);
	}

	// GBN协议中不再需要waitACK，发送是异步的
	@Override
	public void waitACK() {
		// 在滑动窗口协议中，发送是异步的，不需要等待每个包的ACK
		// 累积确认会自动移动窗口
	}

	// 重传未确认的包（SR协议：选择重传）
	private void retransmitUnackedPackets() {
		System.out.println("Timeout! Checking for unacked packets from byte " + base + " to " + (nextSeqNum - 1));

		boolean hasUnacked = false;
		// 只重传窗口内未确认的包（字节偏移量转换为包索引）
		for (int byteOffset = base; byteOffset < nextSeqNum && byteOffset < base + WINDOW_SIZE_BYTES; byteOffset += 100) {
			int packetIndex = ((byteOffset - 1) / 100) % 100;
			System.out.println("Checking byte " + byteOffset + ": sendBuffer[" + packetIndex + "]=" + (sendBuffer[packetIndex] != null) + ", acked[" + packetIndex + "]=" + acked[packetIndex]);
			if (sendBuffer[packetIndex] != null && !acked[packetIndex]) {
				System.out.println("Retransmitting packet seq: " + sendBuffer[packetIndex].getTcpH().getTh_seq());
				udt_send(sendBuffer[packetIndex]);
				hasUnacked = true;
			}
		}

		// 如果还有未确认的包，重启计时器
		if (hasUnacked) {
			timer.cancel();
			timer = new UDT_Timer();
			timer.schedule(new SR_RetransTask(this), 3000);
		}
	}

	@Override
	//接收到ACK报文：检查校验和，将确认号插入ack队列;NACK的确认号为－1；不需要修改
	public void recv(TCP_PACKET recvPack) {
		System.out.println("Receive ACK Number： "+ recvPack.getTcpH().getTh_ack());

		// 检查校验和
		if(CheckSum.computeChkSum(recvPack) == recvPack.getTcpH().getTh_sum()) {
			// 校验和正确，处理独立确认
			int ackNum = recvPack.getTcpH().getTh_ack();
			System.out.println("ACK checksum correct, received ACK: " + ackNum);

			// SR协议：标记对应的包为已确认（只确认窗口内的包）
			// ACK n 表示期望下一个字节从 n 开始，所以确认的是 seq (n-100)
			int confirmedSeq = ackNum - 100; // ACK 101 确认 seq 1, ACK 701 确认 seq 601
			if (confirmedSeq >= base && confirmedSeq < nextSeqNum) {
				int packetIndex = ((confirmedSeq - 1) / 100) % 100; // 字节偏移量转包索引
			if (!acked[packetIndex]) {
				acked[packetIndex] = true;
					System.out.println("Packet byte " + confirmedSeq + " acknowledged by ACK " + ackNum);
				}

				// 移动窗口：从base开始找到最早的未确认包
				int oldBase = base;
				while (base < nextSeqNum) {
					int idx = ((base - 1) / 100) % 100; // 字节偏移量转包索引
					// 验证：sendBuffer中的包seq号必须与base一致，且已确认
					if (sendBuffer[idx] != null && sendBuffer[idx].getTcpH().getTh_seq() == base && acked[idx]) {
						acked[idx] = false; // 重置状态，为下次使用做准备
						sendBuffer[idx] = null; // 清空已确认的包
						base += 100; // 按字节偏移量递增
					} else {
						// 未确认或包不存在，停止移动
						break;
					}
				}
				
				if (base != oldBase) {
					System.out.println("Window moved from byte " + oldBase + " to " + base);
				}
			} else {
				System.out.println("ACK " + ackNum + " out of window [" + base + ", " + (nextSeqNum-1) + "], ignored");
			}

				// 如果还有未确认的包，重启计时器
				if (base < nextSeqNum) {
					timer.cancel();
					timer = new UDT_Timer();
					timer.schedule(new SR_RetransTask(this), 3000);
				} else {
					// 所有包都已确认，取消计时器
					timer.cancel();
			}
		} else {
			System.out.println("ACK checksum error, discarding packet");
		}

	    System.out.println();
	}

}
