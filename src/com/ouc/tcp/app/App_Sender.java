package com.ouc.tcp.app;

import com.ouc.tcp.test.TCP_Sender_GBN;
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

public class App_Sender {
    private static Key key;
    private static final int DATA_GROUP_SIZE = 100;
    private static final int ACK_WAIT_MILLIS = 5000;
    private static int[] appData = new int[DATA_GROUP_SIZE];
    private static TCP_Sender_GBN tcpSender = new TCP_Sender_GBN();
    private static boolean quickTestMode = false;

    public static void setQuickTestMode(boolean quickMode) {
        quickTestMode = quickMode;
    }

    public static void main(String[] args) {
        System.out.println("** TCP_Sender_GBN: Starting data transmission automatically...");
        App_Sender.getKey("OUCnet2012$#@!");

        int maxPackets = quickTestMode ? 1 : Integer.MAX_VALUE;
        File fr = new File("ENCDA.tcp");
        String encStr;
        String dataStr;
        int dataNum = 0;
        int packetCount = 0;

        try (BufferedReader reader = new BufferedReader(new FileReader(fr))) {
            while ((encStr = reader.readLine()) != null && packetCount < maxPackets) {
                dataStr = App_Sender.getDesString(encStr);
                appData[dataNum++] = Integer.parseInt(dataStr);

                if (dataNum < DATA_GROUP_SIZE) continue;

                tcpSender.rdt_send(packetCount++, appData.clone());
                dataNum = 0;

                if (!quickTestMode) {
                    try {
                        Thread.sleep(10);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }
            }
            System.out.println("Data transmission completed. Total packets sent: " + packetCount);
            System.out.println("Waiting for remaining ACKs...");
            Thread.sleep(ACK_WAIT_MILLIS);
            System.out.println("\n**************** TCP_Sender_GBN: Data sending ends. ****************\n");
        } catch (FileNotFoundException e) {
            System.out.println("ENCDA.tcp file not found!");
            e.printStackTrace();
        } catch (IOException e) {
            System.out.println("Error reading ENCDA.tcp file!");
            e.printStackTrace();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            e.printStackTrace();
        }
    }

    private static void getKey(String strKey) {
        try {
            KeyGenerator _generator = KeyGenerator.getInstance("DES");
            SecureRandom secureRandom = SecureRandom.getInstance("SHA1PRNG");
            secureRandom.setSeed(strKey.getBytes());
            _generator.init(secureRandom);
            key = _generator.generateKey();
            _generator = null;
        }
        catch (Exception e) {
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

