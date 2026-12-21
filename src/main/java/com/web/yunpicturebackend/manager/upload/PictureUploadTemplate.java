package com.web.yunpicturebackend.manager.upload;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Date;

import javax.annotation.Resource;
import javax.imageio.ImageIO;

import com.web.yunpicturebackend.exception.BusinessException;
import com.web.yunpicturebackend.exception.ErrorCode;
import com.web.yunpicturebackend.manager.OssManager;
import com.web.yunpicturebackend.model.dto.file.UploadPictureResult;

import cn.hutool.core.date.DateUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.NumberUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public abstract class PictureUploadTemplate {

  @Resource
  private OssManager ossManager;

  /**
   * 上传图片
   *
   * @param inputSource      文件
   * @param uploadPathPrefix 上传路径前缀
   * @return
   */
  public UploadPictureResult uploadPicture(Object inputSource, String uploadPathPrefix) {
    // 1. 校验图片
    validPicture(inputSource);
    // 2. 图片上传地址
    String uuid = RandomUtil.randomString(16);
    String originalFilename = getOriginFilename(inputSource);
    String suffix = FileUtil.getSuffix(originalFilename);
    // 自己拼接文件上传路径，而不是使用原始文件名称，可以增强安全性
    String uploadFilename = String.format("%s_%s.%s", DateUtil.formatDate(new Date()), uuid, suffix);
    String uploadPath = String.format("%s/%s", uploadPathPrefix, uploadFilename);
    File file = null;
    try {
      // 3. 创建临时文件，获取文件到服务器
      file = File.createTempFile("yunpicture-upload-", null);
      // 处理文件来源
      processFile(inputSource, file);
      // 4. 上传图片到阿里云 OSS
      ossManager.putObject(uploadPath, file);
      // 5. 读取图片元信息并封装返回结果
      String url = ossManager.getUrl(uploadPath);
      String format = StrUtil.blankToDefault(suffix, "unknown").toLowerCase();
      int picWidth = 0;
      int picHeight = 0;
      String picColor = "0xFFFFFF";
      BufferedImage image;
      try {
        image = ImageIO.read(file);
      } catch (Exception e) {
        log.warn("读取图片信息失败，filename={}", originalFilename, e);
        image = null;
      }
      if (image != null) {
        picWidth = image.getWidth();
        picHeight = image.getHeight();
        picColor = averageColor(image);
      }
      UploadPictureResult result = new UploadPictureResult();
      result.setUrl(url);
      // 当前 OSS 版本直接返回原图地址；前端会使用 thumbnailUrl ?? url 展示列表
      result.setThumbnailUrl(url);
      result.setPicName(FileUtil.mainName(originalFilename));
      result.setPicSize(file.length());
      result.setPicWidth(picWidth);
      result.setPicHeight(picHeight);
      result.setPicScale(picHeight > 0
          ? NumberUtil.round(picWidth * 1.0 / picHeight, 2).doubleValue()
          : 0.0);
      result.setPicFormat(format);
      result.setPicColor(picColor);
      return result;
    } catch (BusinessException e) {
      throw e;
    } catch (Exception e) {
      log.error("图片上传到对象存储失败", e);
      throw new BusinessException(ErrorCode.SYSTEM_ERROR, "上传失败");
    } finally {
      // 6. 临时文件清理
      this.deleteTempFile(file);
    }
  }

  /**
   * 校验输入源（本地文件或 URL）
   */
  protected abstract void validPicture(Object inputSource);

  /**
   * 获取输入源的原始文件名
   */
  protected abstract String getOriginFilename(Object inputSource);

  /**
   * 处理输入源并生成本地临时文件
   */
  protected abstract void processFile(Object inputSource, File file) throws Exception;

  /**
   * 计算图片平均颜色，格式为 0xRRGGBB
   */
  private String averageColor(BufferedImage image) {
    int width = image.getWidth();
    int height = image.getHeight();
    if (width <= 0 || height <= 0) {
      return "0xFFFFFF";
    }
    int stepX = Math.max(1, width / 64);
    int stepY = Math.max(1, height / 64);
    long red = 0;
    long green = 0;
    long blue = 0;
    long count = 0;
    for (int y = 0; y < height; y += stepY) {
      for (int x = 0; x < width; x += stepX) {
        int rgb = image.getRGB(x, y);
        red += (rgb >> 16) & 0xFF;
        green += (rgb >> 8) & 0xFF;
        blue += rgb & 0xFF;
        count++;
      }
    }
    if (count == 0) {
      return "0xFFFFFF";
    }
    return String.format("0x%02X%02X%02X", red / count, green / count, blue / count);
  }

  /**
   * 清理临时文件
   *
   * @param file
   */
  public void deleteTempFile(File file) {
    if (file == null) {
      return;
    }
    // 删除临时文件
    boolean deleteResult = file.delete();
    if (!deleteResult) {
      log.error("file delete error, filepath = {}", file.getAbsolutePath());
    }
  }
}
