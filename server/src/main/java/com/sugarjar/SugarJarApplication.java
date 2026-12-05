package com.sugarjar;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

// 登录走手机号验证码 + JWT，不需要 Spring Security 默认的用户名密码
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
@MapperScan("com.sugarjar.module.**.mapper")
public class SugarJarApplication {

    public static void main(String[] args) {
        SpringApplication.run(SugarJarApplication.class, args);
    }
}
