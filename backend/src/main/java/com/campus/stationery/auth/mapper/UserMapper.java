package com.campus.stationery.auth.mapper;

import com.campus.stationery.auth.model.UserAccount;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserMapper {
    UserAccount findByUsername(String username);
    UserAccount findByEmail(String email);
    void insert(@Param("username") String username, @Param("email") String email,
                @Param("hash") String hash, @Param("now") LocalDateTime now);
}
