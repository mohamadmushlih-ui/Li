/***************************2.1: ACK/NACK
**************************** Feng Hong; 2015-12-09*/

package com.ouc.tcp.test;

import com.ouc.tcp.client.TCP_Sender_ADT;
import com.ouc.tcp.client.UDT_RetransTask;
import com.ouc.tcp.client.UDT_Timer;
import com.ouc.tcp.message.*;
import com.ouc.tcp.tool.TCP_TOOL;

public class TCP_Sender_SW extends TCP_Sender_ADT {

	private TCP_PACKET tcpPack;	//待发送的TCP数据报
	private volatile int flag = 0;
	private UDT_Timer timer;	// 计时器

	// Stop-and-Wait协议变量
	private int nextSeqNum = 1;	// 下一个要发送数据的字节偏移量
	private boolean waitingForAck = false; // 是否正在等待ACK
	private TCP_PACKET unackedPacket; // 未确认的包

	// 自定义重传任务类
	private class SW_RetransTask extends java.util.TimerTask {
		private TCP_Sender_SW sender;

		public SW_RetransTask(TCP_Sender_SW sender) {
			this.sender = sender;
		}

		@Override
		public void run() {
			sender.retransmitPacket();
		}
	}
	
	/*构造函数*/
	public TCP_Sender_SW() {
		super();	//调用超类构造函数
		// 注意：不能直接调用super.initTCP_Sender(this)，因为类型不匹配
		this.timer = new UDT_Timer();	// 初始化计时器
	}
	
	@Override
	//可靠发送（应用层调用）：封装应用层数据，产生TCP数据报；需要修改
	public void rdt_send(int dataIndex, int[] appData) {

		// SW协议：等待前一个包的ACK
		while (waitingForAck) {
			try {
				Thread.sleep(1); // 等待ACK到达
			} catch (InterruptedException e) {
				e.printStackTrace();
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

		// 缓存未确认的包
		unackedPacket = tcpPack;
		waitingForAck = true;

		//发送TCP数据报
		udt_send(tcpPack);
		System.out.println("Sent packet with seq: " + seqNum);

		// 启动计时器，等待ACK
		timer.cancel();
		timer = new UDT_Timer();
		timer.schedule(new SW_RetransTask(this), 3000);

		// SW协议中，发送后立即返回，让应用层等待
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
	
	// 重传未确认的包（SW协议）
	private void retransmitPacket() {
		System.out.println("Timeout! Retransmitting packet with seq: " + unackedPacket.getTcpH().getTh_seq());

		// 重传未确认的包
		udt_send(unackedPacket);

		// 重启计时器
		timer.cancel();
		timer = new UDT_Timer();
		timer.schedule(new SW_RetransTask(this), 3000);
	}

	// SW协议中不需要waitACK，发送是同步的
	@Override
	public void waitACK() {
		// 在Stop-and-Wait协议中，发送是同步的
		// rdt_send方法会等待ACK后才允许发送下一个包
	}

	@Override
	//接收到ACK报文：检查校验和，将确认号插入ack队列;NACK的确认号为－1；不需要修改
	public void recv(TCP_PACKET recvPack) {
		System.out.println("Receive ACK Number： "+ recvPack.getTcpH().getTh_ack());

		// 检查校验和
		if(CheckSum.computeChkSum(recvPack) == recvPack.getTcpH().getTh_sum()) {
			// 校验和正确，处理ACK
			int ackByteOffset = recvPack.getTcpH().getTh_ack();
			System.out.println("ACK checksum correct, received ACK: " + ackByteOffset);

			// SW协议：如果ACK确认了当前未确认的包
			if (waitingForAck && ackByteOffset == nextSeqNum + 100) {
				System.out.println("ACK received for packet seq: " + nextSeqNum);
				waitingForAck = false;
				nextSeqNum += 100; // 移动到下一个序列号
				timer.cancel(); // 取消计时器
				System.out.println("Ready to send next packet");
			}
		} else {
			System.out.println("ACK checksum error, discarding packet");
		}

	    System.out.println();
	}
	
}
