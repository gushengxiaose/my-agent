package com.cyong.myagent.application;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Service
public class TimeService {

    public String currentTime() {
        LocalDateTime now = LocalDateTime.now();

        return "现在时间是：" + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
}