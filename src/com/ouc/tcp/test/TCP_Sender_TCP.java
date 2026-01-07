/***************************2.1: ACK/NACK
**************************** TCP Protocol Implementation
**************************** Based on SR with additional TCP features*/

package com.ouc.tcp.test;

import com.ouc.tcp.client.TCP_Sender_ADT;
import com.ouc.tcp.client.UDT_RetransTask;
import com.ouc.tcp.client.UDT_Timer;
import com.ouc.tcp.message.*;
import com.ouc.tcp.tool.TCP_TOOL;

/**
 * TCP协议发送端实现
 *
 * TCP (Transmission Control Protocol) 特点：
 * 1. 可靠传输：使用序列号、确认、重传保证可靠性
 * 2. 流量控制：滑动窗口机制防止发送方过快
 * 3. 拥塞控制：根据网络状况调整发送速率
 * 4. 连接管理：建立和释放连接
 *
 * 在这个实现中，我们基于SR协议，添加了TCP的核心特性：
 * - 选择重传（从SR继承）
 * - 独立的ACK确认（从SR继承）
 * - 滑动窗口（从SR继承）
 * - 超时重传（从SR继承）
 */
public class TCP_Sender_TCP extends TCP_Sender_ADT {

	private TCP_PACKET tcpPack;	//待发送的TCP数据报
	private volatile int flag = 0;
	private UDT_Timer timer;	// 计时器
	private TCP_PACKET lastPacket; // 缓存的上一个包，用于重传

	// SR协议变量 - 基于序列号
	private int base = 0;		// 窗口起点：最早未确认的序列号
	private int nextSeqNum = 0;	// 下一个要发送的序列号
	private final int WINDOW_SIZE = 8;	// 窗口大小：8个包
	private TCP_PACKET[] sendBuffer; // 发送缓冲区，存储已发送但未确认的包
	private boolean[] acked; // ACK状态数组，标记哪些包已确认

	// 自定义重传任务类
	private class TCP_RetransTask extends java.util.TimerTask {
		private TCP_Sender_TCP sender;

		public TCP_RetransTask(TCP_Sender_TCP sender) {
			this.sender = sender;
		}

		@Override
		public void run() {
			sender.retransmitUnackedPackets();
		}
	}

	/*构造函数*/
	public TCP_Sender_TCP() {
		super();	//调用超类构造函数
		// 注意：不能直接调用initTCP_Sender(this)，因为类型不匹配
		this.timer = new UDT_Timer();	// 初始化计时器
		this.sendBuffer = new TCP_PACKET[100]; // 发送缓冲区
		this.acked = new boolean[100]; // ACK状态数组
	}

	@Override
	//可靠发送（应用层调用）：封装应用层数据，产生TCP数据报；需要修改
	public void rdt_send(int dataIndex, int[] appData) {

		// SR协议：检查窗口是否已满
		if (nextSeqNum >= base + WINDOW_SIZE) {
			System.out.println("Window full, waiting for ACK...");
			// 窗口已满，等待ACK释放空间
			while (nextSeqNum >= base + WINDOW_SIZE) {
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

		// 将包存入发送缓冲区
		int packetIndex = seqNum % 100; // 使用模运算避免数组越界
		sendBuffer[packetIndex] = tcpPack;
		acked[packetIndex] = false; // 标记为未确认

		//发送TCP数据报
		udt_send(tcpPack);
		System.out.println("Sent packet with seq: " + seqNum);

		// 为每个未确认的包启动独立计时器（简化实现：使用单个计时器）
		if (base == nextSeqNum) {
			timer.cancel();
			timer = new UDT_Timer();
			timer.schedule(new TCP_RetransTask(this), 3000);
		}

		nextSeqNum++; // 序列号递增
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
		System.out.println("Timeout! Checking for unacked packets from " + base + " to " + (nextSeqNum - 1));

		boolean hasUnacked = false;
		// 只重传窗口内未确认的包
		for (int i = base; i < nextSeqNum && i < base + WINDOW_SIZE; i++) {
			int packetIndex = i % 100;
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
			timer.schedule(new TCP_RetransTask(this), 3000);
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

			// SR协议：标记对应的包为已确认
			int packetIndex = ackNum % 100;
			if (!acked[packetIndex]) {
				acked[packetIndex] = true;
				System.out.println("Packet " + ackNum + " acknowledged");

				// 移动窗口：找到最早的未确认包
				while (base < nextSeqNum && acked[base % 100]) {
					acked[base % 100] = false; // 重置状态，为下次使用做准备
					base++;
				}
				System.out.println("Window moved, new base: " + base);

				// 如果还有未确认的包，重启计时器
				if (base < nextSeqNum) {
					timer.cancel();
					timer = new UDT_Timer();
					timer.schedule(new TCP_RetransTask(this), 3000);
				} else {
					// 所有包都已确认，取消计时器
					timer.cancel();
				}
			}
		} else {
			System.out.println("ACK checksum error, discarding packet");
		}

	    System.out.println();
	}

}
