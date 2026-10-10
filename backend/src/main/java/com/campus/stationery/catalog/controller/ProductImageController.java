package com.campus.stationery.catalog.controller;
import com.campus.stationery.catalog.service.ProductImageStorage;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import com.campus.stationery.common.exception.BusinessException;
import java.util.Set;

@RestController
public class ProductImageController {
    private final ProductImageStorage storage;
    public ProductImageController(ProductImageStorage storage){this.storage=storage;}
    @PostMapping(value="/api/admin/uploads/images",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductImageStorage.Uploaded> upload(@RequestParam(value="file",required=false) MultipartFile file, MultipartHttpServletRequest request){
        if (!request.getMultiFileMap().keySet().equals(Set.of("file")) || request.getFiles("file").size()!=1) {
            throw new BusinessException("VALIDATION_ERROR","请使用file字段上传一张图片",HttpStatus.BAD_REQUEST);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(storage.upload(file));
    }
    @GetMapping("/media/products/{name}") public ResponseEntity<byte[]> image(@PathVariable String name){
        byte[] bytes=storage.read(name);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(storage.contentType(name))).header("X-Content-Type-Options","nosniff").header("Cache-Control","public, max-age=86400, immutable").body(bytes);
    }
}
