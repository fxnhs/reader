package com.example.workshoplibrary.service.Impl;

import com.example.workshoplibrary.Exception.ApiException;
import com.example.workshoplibrary.dto.GroupInfo;
import com.example.workshoplibrary.service.BaseApiService;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

/**
 * 扫码和群组服务
 */
public class GroupService extends BaseApiService {
    private static final Logger logger = LoggerFactory.getLogger(GroupService.class);

    /**
     * 创建新群组
     */
    public GroupInfo createGroup() throws ApiException {
        logger.info("创建新设备群组");
        return post("/groups/create", null, GroupInfo.class);
    }

    /**
     * 加入群组
     */
    public boolean joinGroup(String sharingToken) throws ApiException {
        logger.info("加入群组: {}", sharingToken);
        String result = post("/groups/join?token=" + sharingToken, null, String.class);
        return "success".equals(result);
    }

    /**
     * 获取群组信息
     */
    public GroupInfo getGroupInfo(String groupId) throws ApiException {
        logger.debug("获取群组信息: {}", groupId);
        return get("/groups/" + groupId, GroupInfo.class);
    }

    /**
     * 生成群组二维码
     */
    public Image generateGroupQRCode(String sharingToken, int width, int height) {
        try {
            QRCodeWriter qrCodeWriter = new QRCodeWriter();
            BitMatrix bitMatrix = qrCodeWriter.encode(sharingToken, BarcodeFormat.QR_CODE, width, height);

            BufferedImage bufferedImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    bufferedImage.setRGB(x, y, bitMatrix.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
                }
            }

            return SwingFXUtils.toFXImage(bufferedImage, new WritableImage(width, height));

        } catch (WriterException e) {
            logger.error("生成二维码失败", e);
            return createErrorQRCode(width, height);
        }
    }

    /**
     * 创建错误二维码占位图
     */
    private Image createErrorQRCode(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        // 创建简单的错误提示图像
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                image.setRGB(x, y, (x + y) % 2 == 0 ? 0xFFCC0000 : 0xFFFFFFFF);
            }
        }
        return SwingFXUtils.toFXImage(image, new WritableImage(width, height));
    }

    /**
     * 从图像解析二维码
     */
    public String parseQRCode(Image qrCodeImage) {
        try {
            // 简化实现 - 实际应用中需要使用ZXing的解析功能
            BufferedImage bufferedImage = SwingFXUtils.fromFXImage(qrCodeImage, null);
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(bufferedImage, "png", baos);

            // 这里应该调用二维码解析库
            // 暂时返回示例数据
            return "demo-sharing-token-12345";

        } catch (Exception e) {
            logger.error("解析二维码失败", e);
            return null;
        }
    }

    /**
     * 获取群组设备列表
     */
    public String[] getGroupDevices(String groupId) throws ApiException {
        logger.debug("获取群组设备列表: {}", groupId);
        String result = get("/groups/" + groupId + "/devices", String.class);
        return result.split(",");
    }

    /**
     * 离开群组
     */
    public boolean leaveGroup(String groupId) throws ApiException {
        logger.info("离开群组: {}", groupId);
        String result = post("/groups/" + groupId + "/leave", null, String.class);
        return "success".equals(result);
    }
}
