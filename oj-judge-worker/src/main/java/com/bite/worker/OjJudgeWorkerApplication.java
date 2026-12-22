package com.bite.worker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 判题执行器启动入口。
 * <p>
 * 通过 judge.worker.mode 切换运行形态：consumer=常驻消费判题队列；job=一次性拉取若干条后退出。
 */
@SpringBootApplication(scanBasePackages = "com.bite")
public class OjJudgeWorkerApplication {
    public static void main(String[] args) {
        SpringApplication.run(OjJudgeWorkerApplication.class, args);
    }
}
