package com.ouc.tcp.app;

import com.ouc.tcp.test.TCP_Sender_SW;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.security.Key;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;

public class App_Sender_SW {
    private static Key key;
    private static final int dataGroupSize = 100;
    private static int[] appData;
    private static TCP_Sender_SW tcpSender;
    private static boolean quickTestMode = false;

    static {
        appData = new int[100];
        tcpSender = new TCP_Sender_SW();
    }

    public static void setQuickTestMode(boolean quickMode) {
        quickTestMode = quickMode;
    }

    public static void main(String[] args) {
        System.out.println("** TCP_Sender_SW: Starting data transmission automatically...");
        // 自动开始传输，不需要用户输入
        App_Sender_SW.getKey("OUCnet2012$#@!");

        // 检查是否是快速测试模式
        int maxPackets = quickTestMode ? 1 : Integer.MAX_VALUE; // 超快速测试只发送1个包

        File fr = new File("ENCDA.tcp");
        String encStr = "";
        String dataStr = "";
        int dataNum = 0;
        int packetCount = 0;

        try {
            BufferedReader reader = new BufferedReader(new FileReader(fr));
            while ((encStr = reader.readLine()) != null && packetCount < maxPackets) {
                dataStr = App_Sender_SW.getDesString(encStr);
                App_Sender_SW.appData[dataNum++ % 100] = Integer.parseInt(dataStr);
                if (dataNum % 100 != 0) continue;

                // 发送数据包
                tcpSender.rdt_send(packetCount++, App_Sender_SW.appData.clone());
                dataNum = 0;

                // 在非快速测试模式下，短暂延迟以观察实时传输
                if (!quickTestMode) {
                    try {
                        Thread.sleep(10); // 10ms延迟，让接收端有时间处理
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
            reader.close();
        } catch (FileNotFoundException e) {
            System.out.println("ENCDA.tcp file not found!");
            e.printStackTrace();
        } catch (IOException e) {
            System.out.println("Error reading ENCDA.tcp file!");
            e.printStackTrace();
        }

        System.out.println("Data transmission completed. Total packets sent: " + packetCount);
        System.out.println("Waiting for remaining ACKs...");

        // 等待一段时间让所有ACK到达
        try {
            Thread.sleep(5000); // 等待5秒确保所有ACK都被处理
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        System.out.println("**************** TCP_Sender_SW: Data sending ends. ****************");
    }

    private static void getKey(String strKey) {
        try {
            KeyGenerator _generator = KeyGenerator.getInstance("DES");
            SecureRandom secureRandom = SecureRandom.getInstance("SHA1PRNG");
            secureRandom.setSeed(strKey.getBytes());
            _generator.init(secureRandom);
            key = _generator.generateKey();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static String getDesString(String strMi) {
        try {
            Base64.Decoder base64De = Base64.getDecoder();
            byte[] byteMi = base64De.decode(strMi);
            byte[] byteMing = getDesCode(byteMi);
            return new String(byteMing, "UTF8");
        } catch (Exception e) {
            e.printStackTrace();
            return "";
        }
    }

    private static byte[] getDesCode(byte[] byteD) {
        try {
            Cipher cipher = Cipher.getInstance("DES");
            cipher.init(Cipher.DECRYPT_MODE, key);
            return cipher.doFinal(byteD);
        } catch (Exception e) {
            e.printStackTrace();
            return new byte[0];
        }
    }
}
