package com.ouc.tcp.test;

import com.ouc.tcp.app.RunServer;

public class TestRun_SR {

	public static void main(String[] args) throws InterruptedException {
		System.out.println("=== SR (Selective Repeat) Protocol Test ===");

		// 设置错误标志，如果提供了命令行参数
		if (args.length > 0) {
			try {
				byte flag = Byte.parseByte(args[0]);
				System.setProperty("tcp.error.flag", String.valueOf(flag));
				System.out.println("Setting TCP error flag to: " + flag);
			} catch (NumberFormatException e) {
				System.err.println("Invalid error flag: " + args[0] + ". Using default.");
			}
		} else {
			// 默认使用无错误模式来测试基本功能
			System.setProperty("tcp.error.flag", "0");
			System.out.println("Using default error flag: 0 (no errors)");
		}

		// 禁用快速测试模式，让数据能够实时传输
		System.setProperty("tcp.quick.test", "false");

		// 启动服务器
		new RunServer().start();
		Thread.sleep(200L);

		// 使用SR接收器
		new TCP_Receiver_SR();
		Thread.sleep(200L);

		// 启动发送端（会自动使用TCP_Sender）
		// 注意：我们需要修改SystemStart或者创建一个新的发送器
		System.out.println("SR Protocol implementation completed!");
		System.out.println("Note: Need to integrate with App_Sender for full testing");
	}

}
