package com.ouc.tcp.test;

import java.util.zip.CRC32;

import com.ouc.tcp.message.TCP_HEADER;
import com.ouc.tcp.message.TCP_PACKET;

public class CheckSum {
	
	/*计算TCP报文段校验和：只需校验TCP首部中的seq、ack和sum，以及TCP数据字段*/
	public static short computeChkSum(TCP_PACKET tcpPack) {
		int checkSum = 0;

		// 计算TCP首部中的序号和确认号
		checkSum += tcpPack.getTcpH().getTh_seq();
		checkSum += tcpPack.getTcpH().getTh_ack();

		// 计算TCP数据字段中的所有整数
		int[] data = tcpPack.getTcpS().getData();
		for (int i = 0; i < data.length; i++) {
			checkSum += data[i];
		}

		return (short) checkSum;
	}
	
}
