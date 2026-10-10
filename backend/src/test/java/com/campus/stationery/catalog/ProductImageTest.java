package com.campus.stationery.catalog;
import com.fasterxml.jackson.databind.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test") @Transactional
class ProductImageTest {
    static final Path directory=temp();
    static Path temp(){try{return Files.createTempDirectory("stationery-image-test-");}catch(IOException ex){throw new UncheckedIOException(ex);}}
    @DynamicPropertySource static void storage(DynamicPropertyRegistry registry){registry.add("storage.product-images",directory::toString);}
    @Autowired MockMvc mvc;@Autowired ObjectMapper json;
    byte[] png(int width,int height) throws Exception {var out=new ByteArrayOutputStream();ImageIO.write(new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB),"png",out);return out.toByteArray();}
    JsonNode upload(byte[] bytes,int status) throws Exception {
        return json.readTree(mvc.perform(multipart("/api/admin/uploads/images").file(new MockMultipartFile("file","../../pretend.html","text/html",bytes)).with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().is(status)).andReturn().getResponse().getContentAsString());
    }
    @AfterAll static void clean() throws Exception {try(var files=Files.list(directory)){for(var p:files.toList())Files.delete(p);}Files.delete(directory);}
    @Test void decodesRenamesServesAndAttachesThenClears() throws Exception {
        var data=upload(png(8,8),201);String path=data.get("imagePath").asText();assertTrue(path.matches("/media/products/[0-9a-f]{32}\\.png"));assertEquals("image/png",data.get("contentType").asText());
        byte[] stored=Files.readAllBytes(directory.resolve(path.substring(path.lastIndexOf('/')+1)));assertEquals(stored.length,data.get("size").asInt());assertNotNull(ImageIO.read(new ByteArrayInputStream(stored)));
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(content().contentType("image/png")).andExpect(header().string("X-Content-Type-Options","nosniff")).andExpect(content().bytes(stored));
        mvc.perform(patch("/api/admin/products/105").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"imagePath\":\""+path+"\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.imagePath").value(path));
        mvc.perform(get("/api/products/105")).andExpect(jsonPath("$.imagePath").value(path));
        mvc.perform(patch("/api/admin/products/105").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"name\":\"保留图片\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.imagePath").value(path));
        mvc.perform(patch("/api/admin/products/105").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"imagePath\":null}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.imagePath").isEmpty());
        assertTrue(Files.exists(directory.resolve(path.substring(path.lastIndexOf('/')+1))));
    }
    @Test void invalidEmptyLargeAndOversizedDimensionsRejected() throws Exception {
        upload(new byte[0],400);upload("<svg><script>alert(1)</script></svg>".getBytes(),415);upload(new byte[2097153],413);upload(png(4097,1),400);
        byte[] truncated=java.util.Arrays.copyOf(png(8,8),20);upload(truncated,415);
        mvc.perform(multipart("/api/admin/uploads/images").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isBadRequest());
    }
    @Test void permissionAndCsrfAreRequired() throws Exception {
        var file=new MockMultipartFile("file","a.png","image/png",png(1,1));
        mvc.perform(multipart("/api/admin/uploads/images").file(file).with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(multipart("/api/admin/uploads/images").file(file).with(user("student").roles("CUSTOMER")).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(multipart("/api/admin/uploads/images").file(file).with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
    }
    @Test void repeatedFilesAreRejected() throws Exception {
        var first=new MockMultipartFile("file","a.png","image/png",png(1,1));
        var second=new MockMultipartFile("file","b.png","image/png",png(1,1));
        mvc.perform(multipart("/api/admin/uploads/images").file(first).file(second).with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isBadRequest());
    }
    @org.junit.jupiter.params.ParameterizedTest @org.junit.jupiter.params.provider.ValueSource(strings={"jpeg","webp"})
    void jpegAndWebpDecodeAndNormalize(String format) throws Exception {
        byte[] bytes;
        if(format.equals("webp"))bytes=java.util.Base64.getDecoder().decode("UklGRh4AAABXRUJQVlA4TBEAAAAvAUAAAAdQraKUp/+BiOh/AAA=");
        else{var out=new ByteArrayOutputStream();ImageIO.write(new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB),"jpeg",out);bytes=out.toByteArray();}
        var uploaded=upload(bytes,201);assertEquals(format.equals("jpeg")?"image/jpeg":"image/png",uploaded.get("contentType").asText());
        mvc.perform(get(uploaded.get("imagePath").asText())).andExpect(status().isOk());
    }
    @Test void nonMultipartBodyIsUnsupported() throws Exception {
        mvc.perform(post("/api/admin/uploads/images").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content("{}"))
                .andExpect(status().isUnsupportedMediaType());
    }
    @Test void cannotReferenceExternalMissingOrArbitraryLocalPaths() throws Exception {
        for(String path:new String[]{"https://evil.test/a.png","/media/products/"+"0".repeat(32)+".png","/media/products/../secret.txt","C:/secret.png"})
            mvc.perform(patch("/api/admin/products/105").with(user("admin").roles("ADMIN")).with(csrf()).contentType("application/json").content(json.writeValueAsString(java.util.Map.of("imagePath",path))))
                    .andExpect(status().isBadRequest());
        mvc.perform(get("/media/products/"+"0".repeat(32)+".png")).andExpect(status().isNotFound());
        mvc.perform(get("/media/products/secret.txt")).andExpect(status().isNotFound());
    }
}
