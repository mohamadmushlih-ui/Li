/***************************2.1: ACK/NACK
**************************** Feng Hong; 2015-12-09*/

package com.ouc.tcp.test;

import com.ouc.tcp.client.TCP_Sender_ADT;
import com.ouc.tcp.client.UDT_Timer;
import com.ouc.tcp.config.Constant;
import com.ouc.tcp.message.*;
import com.ouc.tcp.client.ListenACK_ADT;

public class TCP_Sender_GBN extends TCP_Sender_ADT {

	private TCP_PACKET tcpPack;	//待发送的TCP数据报
	private UDT_Timer timer;	// 计时器

	// 滑动窗口变量 (GBN协议) - 基于字节偏移量
	private int base = 1;		// 窗口起点：最早未确认数据的字节偏移量
	private int nextSeqNum = 1;	// 下一个要发送数据的字节偏移量
	private final int WINDOW_SIZE_BYTES = 800;	// 窗口大小（字节）：8包 * 100字节/包
	private TCP_PACKET[] sendBuffer; // 发送缓冲区，存储已发送但未确认的包

	// 自定义重传任务类
	private class GBN_RetransTask extends java.util.TimerTask {
		private TCP_Sender_GBN sender;

		public GBN_RetransTask(TCP_Sender_GBN sender) {
			this.sender = sender;
		}

		@Override
		public void run() {
			sender.retransmitUnackedPackets();
		}
	}

	/*构造函数*/
	public TCP_Sender_GBN() {
		super();	//调用超类构造函数
		// 注意：不能直接调用super.initTCP_Sender(this)，因为类型不匹配
		// 手动初始化TCP头部、数据段和网络参数
		this.tcpH = new TCP_HEADER();
		this.tcpS = new TCP_SEGMENT();
		this.destinAddr = Constant.LocalAddr;
		this.destinPort = Constant.LocalReceiverPort;
		this.timer = new UDT_Timer();	// 初始化计时器
		new ListenACK_ADT(this.client, this).start();
		this.sendBuffer = new TCP_PACKET[100]; // 初始化发送缓冲区（假设最多100个包）
	}

	@Override
	//可靠发送（应用层调用）：封装应用层数据，产生TCP数据报；需要修改
	public void rdt_send(int dataIndex, int[] appData) {

		// 检查窗口是否已满（基于字节偏移量）
		if (nextSeqNum >= base + WINDOW_SIZE_BYTES) {
			System.out.println("Window full, waiting for ACK...");
			// 窗口已满，等待ACK释放空间
			while (nextSeqNum >= base + WINDOW_SIZE_BYTES) {
				try {
					Thread.sleep(1); // 减少等待时间以加快测试
				} catch (InterruptedException e) {
					e.printStackTrace();
				}
			}
		}

		//生成TCP数据报（设置序号和数据字段）
		int seqNum = nextSeqNum; // 使用连续的序列号
		tcpH.setTh_seq(seqNum);
		tcpS.setData(appData);
		tcpPack = new TCP_PACKET(tcpH, tcpS, destinAddr);

		//计算校验和
		tcpH.setTh_sum(CheckSum.computeChkSum(tcpPack));
		tcpPack.setTcpH(tcpH);

		// 将包存入发送缓冲区（字节偏移量转换为包索引）：存一份快照避免后续修改影响已发送包
		int packetIndex = (nextSeqNum - 1) / 100;
		try {
			sendBuffer[packetIndex % 100] = (TCP_PACKET) tcpPack.clone();
		} catch (CloneNotSupportedException e) {
			e.printStackTrace();
			sendBuffer[packetIndex % 100] = tcpPack;
		}

		//发送TCP数据报
		udt_send(tcpPack);
		System.out.println("Sent packet with seq: " + seqNum);

		// 如果这是第一个未确认的数据，启动计时器
		if (base == nextSeqNum) {
			timer.cancel();
			timer = new UDT_Timer();
			timer.schedule(new GBN_RetransTask(this), 3000);
		}

		nextSeqNum += 100; // 按字节偏移量递增（每个包100字节）

		// 不再等待ACK，而是让应用层继续调用rdt_send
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

	// 重传所有未确认的包（GBN协议）
	private void retransmitUnackedPackets() {
		System.out.println("Timeout! Retransmitting unacked packets from byte " + base + " to " + (nextSeqNum - 1));

		// 计算需要重传的包范围（字节偏移量转换为包索引）
		int startPacketIndex = (base - 1) / 100;  // 字节偏移量转包索引：(offset-1)/100
		int endPacketIndex = (nextSeqNum - 1) / 100;  // 结束包索引

		System.out.println("Retransmitting packets from index " + startPacketIndex + " to " + endPacketIndex);

		for (int i = startPacketIndex; i < endPacketIndex; i++) {
			TCP_PACKET packet = sendBuffer[i % 100];
			if (packet != null) {
				System.out.println("Retransmitting packet seq: " + packet.getTcpH().getTh_seq());
				udt_send(packet);
			}
		}

		// 重启计时器
		if (base < nextSeqNum) {
			timer.cancel();
			timer = new UDT_Timer();
			timer.schedule(new GBN_RetransTask(this), 3000);
		}
	}

	@Override
	//接收到ACK报文：检查校验和，将确认号插入ack队列;NACK的确认号为－1；不需要修改
	public void recv(TCP_PACKET recvPack) {
		System.out.println("Receive ACK Number： "+ recvPack.getTcpH().getTh_ack());
		short computed = CheckSum.computeChkSum(recvPack);
		System.out.println("ACK checksum computed: " + computed + " , received: " + recvPack.getTcpH().getTh_sum());

		// 检查校验和
		if(computed == recvPack.getTcpH().getTh_sum()) {
			// 校验和正确，处理累积确认
			int ackByteOffset = recvPack.getTcpH().getTh_ack();
			System.out.println("ACK checksum correct, processing cumulative ACK: " + ackByteOffset);

			// GBN累积确认：收到ACK n（字节偏移量）意味着所有字节偏移量 < n 的数据都已确认
			// 因此窗口可以移动到n位置
			if (ackByteOffset > base) {
				System.out.println("Window moving from " + base + " to " + ackByteOffset);
				base = ackByteOffset;
				System.out.println("Window moved, new base: " + base);

				// 如果还有未确认的包，重启计时器
				if (base < nextSeqNum) {
					timer.cancel();
					timer = new UDT_Timer();
					// 为最早的未确认包启动计时器
					timer.schedule(new GBN_RetransTask(this), 3000);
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
