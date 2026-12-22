package com.bite.worker.mq;

import com.bite.common.core.enums.JudgeVerdict;
import com.bite.common.mq.constants.JudgeMqConstants;
import com.bite.common.mq.message.JudgeRunTaskMessage;
import com.bite.worker.judge.JudgeExecutor;
import com.bite.worker.judge.JudgeOutcome;
import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 常驻判题消费者（Pod 池形态）。
 */
@Component
@ConditionalOnProperty(name = "judge.worker.mode", havingValue = "consumer", matchIfMissing = true)
public class JudgeTaskListener {

    private static final Logger log = LoggerFactory.getLogger(JudgeTaskListener.class);

    private final JudgeExecutor judgeExecutor;
    private final JudgeResultProducer resultProducer;

    public JudgeTaskListener(JudgeExecutor judgeExecutor, JudgeResultProducer resultProducer) {
        this.judgeExecutor = judgeExecutor;
        this.resultProducer = resultProducer;
    }

    @RabbitListener(queues = JudgeMqConstants.JUDGE_QUEUE)
    public void consume(JudgeRunTaskMessage task, Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        if (task == null || task.getSubmitId() == null || task.getMessageId() == null) {
            channel.basicNack(deliveryTag, false, false);
            return;
        }
        try {
            JudgeOutcome outcome = judgeExecutor.judge(task);
            resultProducer.send(task, outcome.getVerdict(), outcome.getMessage(), true);
        } catch (Exception ex) {
            log.error("judge task failed, messageId={}", task.getMessageId(), ex);
            resultProducer.send(task, JudgeVerdict.INTERNAL_ERROR.getCode(), "判题机异常: " + ex.getMessage(), false);
        }
        channel.basicAck(deliveryTag, false);
    }
}
