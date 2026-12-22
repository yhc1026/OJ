package com.bite.worker.mq;

import com.bite.common.core.enums.JudgeVerdict;
import com.bite.common.mq.constants.JudgeMqConstants;
import com.bite.common.mq.message.JudgeRunTaskMessage;
import com.bite.worker.judge.JudgeExecutor;
import com.bite.worker.judge.JudgeOutcome;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 一次性判题执行器（Job 形态）：启动后从判题队列拉取若干条消息处理，处理完退出。
 */
@Component
@ConditionalOnProperty(name = "judge.worker.mode", havingValue = "job")
public class JudgeJobRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(JudgeJobRunner.class);

    private final RabbitTemplate rabbitTemplate;
    private final JudgeExecutor judgeExecutor;
    private final JudgeResultProducer resultProducer;
    private final ObjectMapper objectMapper;

    @Value("${judge.worker.job.max-tasks:1}")
    private int maxTasks;

    @Value("${judge.worker.job.idle-timeout-ms:5000}")
    private long idleTimeoutMs;

    public JudgeJobRunner(RabbitTemplate rabbitTemplate,
                          JudgeExecutor judgeExecutor,
                          JudgeResultProducer resultProducer,
                          ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.judgeExecutor = judgeExecutor;
        this.resultProducer = resultProducer;
        this.objectMapper = objectMapper;
    }

    @Override
    public void run(String... args) throws Exception {
        int processed = 0;
        while (processed < maxTasks) {
            Message message = rabbitTemplate.receive(JudgeMqConstants.JUDGE_QUEUE, idleTimeoutMs);
            if (message == null) {
                log.info("job: judge queue empty within {}ms, processed={}", idleTimeoutMs, processed);
                break;
            }
            JudgeRunTaskMessage task = objectMapper.readValue(message.getBody(), JudgeRunTaskMessage.class);
            try {
                JudgeOutcome outcome = judgeExecutor.judge(task);
                resultProducer.send(task, outcome.getVerdict(), outcome.getMessage(), true);
            } catch (Exception ex) {
                log.error("job: judge task failed, messageId={}", task.getMessageId(), ex);
                resultProducer.send(task, JudgeVerdict.INTERNAL_ERROR.getCode(), "判题机异常: " + ex.getMessage(), false);
            }
            processed++;
        }
        log.info("job: finished, processed={}", processed);
    }
}
