package com.bite.worker.mq;

import com.bite.common.mq.constants.JudgeMqConstants;
import com.bite.common.mq.message.JudgeResultMessage;
import com.bite.common.mq.message.JudgeRunTaskMessage;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * 判题结果生产者（judge-worker → 结果队列）。
 */
@Component
public class JudgeResultProducer {

    private final RabbitTemplate rabbitTemplate;

    public JudgeResultProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void send(JudgeRunTaskMessage task, int verdict, String message, boolean success) {
        JudgeResultMessage result = new JudgeResultMessage();
        result.setMessageId(task.getMessageId());
        result.setSubmitId(task.getSubmitId());
        result.setUserId(task.getUserId());
        result.setVerdict(verdict);
        result.setMessage(message);
        result.setSuccess(success);
        rabbitTemplate.convertAndSend(
                JudgeMqConstants.JUDGE_RESULT_EXCHANGE,
                JudgeMqConstants.JUDGE_RESULT_ROUTING_KEY,
                result);
    }
}
