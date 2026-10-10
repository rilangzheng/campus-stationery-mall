package com.campus.stationery.catalog.service;

import com.campus.stationery.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import javax.imageio.*;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;

// 解码后重新编码，仅存图像像素；原文件名、扩展名、MIME不作为可信内容判断。
@Service
public class ProductImageStorage {
    public static final int MAX_BYTES=2097152;
    private final Path root;
    public ProductImageStorage(@Value("${storage.product-images}") String directory){root=Path.of(directory).toAbsolutePath().normalize();}
    public record Uploaded(String imagePath,long size,String contentType){}
    public Uploaded upload(MultipartFile file){
        if(file==null || file.isEmpty())throw error("VALIDATION_ERROR","请选择图片文件",HttpStatus.BAD_REQUEST);
        if(file.getSize()>MAX_BYTES)throw large();
        byte[] encoded;String extension;
        try(var input=new MemoryCacheImageInputStream(file.getInputStream())){
            var readers=ImageIO.getImageReaders(input);if(!readers.hasNext())throw unsupported();
            var reader=readers.next();
            try{
                String format=reader.getFormatName().toLowerCase(Locale.ROOT);
                if(!Set.of("jpeg","jpg","png","webp").contains(format))throw unsupported();
                reader.setInput(input,true,true);int width=reader.getWidth(0),height=reader.getHeight(0);
                if(width<1 || height<1 || width>4096 || height>4096 || (long)width*height>16000000)throw error("VALIDATION_ERROR","图片尺寸最大4096×4096且不超过1600万像素",HttpStatus.BAD_REQUEST);
                var pixels=reader.read(0);if(pixels==null)throw unsupported();
                extension=format.equals("jpeg") || format.equals("jpg")?"jpg":"png";
                if(extension.equals("jpg")){
                    var rgb=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);var graphics=rgb.createGraphics();
                    try{graphics.drawImage(pixels,0,0,null);}finally{graphics.dispose();}pixels=rgb;
                }
                var output=new ByteArrayOutputStream();if(!ImageIO.write(pixels,extension,output))throw unsupported();encoded=output.toByteArray();
                if(encoded.length>MAX_BYTES)throw large();
            }finally{reader.dispose();}
        }catch(IOException | IllegalArgumentException ex){throw unsupported();}
        String name=UUID.randomUUID().toString().replace("-","")+"."+extension;
        try{Files.createDirectories(root);Files.write(root.resolve(name),encoded,StandardOpenOption.CREATE_NEW);}catch(IOException ex){throw error("IMAGE_STORAGE_FAILED","图片保存失败，请稍后重试",HttpStatus.INTERNAL_SERVER_ERROR);}
        return new Uploaded("/media/products/"+name,encoded.length,contentType(name));
    }
    public void requireUploaded(String path){if(path!=null && file(path)==null)throw error("VALIDATION_ERROR","图片路径无效或图片不存在，请重新上传",HttpStatus.BAD_REQUEST);}
    private Path file(String path){
        if(path==null || !path.matches("/media/products/[0-9a-f]{32}\\.(png|jpg)"))return null;
        var target=root.resolve(path.substring("/media/products/".length())).normalize();
        return target.startsWith(root) && Files.isRegularFile(target,LinkOption.NOFOLLOW_LINKS)?target:null;
    }
    public byte[] read(String name){
        var target=file("/media/products/"+name);if(target==null)throw error("RESOURCE_NOT_FOUND","图片不存在",HttpStatus.NOT_FOUND);
        try{return Files.readAllBytes(target);}catch(IOException ex){throw error("RESOURCE_NOT_FOUND","图片不存在",HttpStatus.NOT_FOUND);}
    }
    public String contentType(String name){return name.endsWith(".jpg")?"image/jpeg":"image/png";}
    private BusinessException unsupported(){return error("IMAGE_TYPE_NOT_ALLOWED","图片内容损坏或格式不支持，请使用JPEG、PNG或WebP",HttpStatus.UNSUPPORTED_MEDIA_TYPE);}
    private BusinessException large(){return error("IMAGE_TOO_LARGE","图片或处理后的图片超过2MB，请压缩后重试",HttpStatus.PAYLOAD_TOO_LARGE);}
    private BusinessException error(String code,String message,HttpStatus status){return new BusinessException(code,message,status);}
}
