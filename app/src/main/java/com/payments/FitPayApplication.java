package com.payments;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// com.payments 패키지에 두어서 모든 컨텍스트(com.payments.member, com.payments.payment ...)가 컴포넌트 스캔 대상이 된다.
@SpringBootApplication
public class FitPayApplication {

    public static void main(String[] args) {
        SpringApplication.run(FitPayApplication.class, args);
    }
}
