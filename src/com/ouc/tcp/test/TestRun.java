package com.ouc.tcp.test;

import com.ouc.tcp.app.SystemStart;

public class TestRun {

	public static void main(String[] args) throws InterruptedException {
		// 设置错误标志，如果提供了命令行参数
		if (args.length > 0) {
			try {
				byte flag = Byte.parseByte(args[0]);
				System.setProperty("tcp.error.flag", String.valueOf(flag));
				System.out.println("Setting TCP error flag to: " + flag);

				// 如果提供了第二个参数"quick"，启用快速测试
				if (args.length > 1 && "quick".equals(args[1])) {
					com.ouc.tcp.app.App_Sender.setQuickTestMode(true);
					System.out.println("Quick test mode enabled - sending only 5 packets");
				}
			} catch (NumberFormatException e) {
				System.err.println("Invalid error flag: " + args[0] + ". Using default.");
			}
		}

		// 检查系统属性中的快速测试设置
		if ("true".equals(System.getProperty("tcp.quick.test"))) {
			com.ouc.tcp.app.App_Sender.setQuickTestMode(true);
			System.out.println("Quick test mode enabled via system property - sending only 5 packets");
		}

		SystemStart.main(null);
	}

}
