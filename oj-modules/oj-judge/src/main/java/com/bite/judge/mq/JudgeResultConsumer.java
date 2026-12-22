package com.bite.judge.mq;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bite.common.mq.constants.JudgeMqConstants;
import com.bite.common.mq.message.JudgeResultMessage;
import com.bite.judge.domain.JudgeCodeSubmit;
import com.bite.judge.domain.JudgeMqConsumeLog;
import com.bite.judge.mapper.JudgeCodeSubmitMapper;
import com.bite.judge.mapper.JudgeMqConsumeLogMapper;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.LocalDateTime;

/**
 * 判题结果消费者：消费 judge-worker 回传的结果队列，落库提交状态与消费日志。
 */
@Component
public class JudgeResultConsumer {

    private static final int STATUS_PASS = 0;
    private static final int STATUS_FAIL = 1;
    private static final int STATUS_PENDING = 2;
    private static final int EXE_MSG_MAX = 1024;

    private final JudgeCodeSubmitMapper judgeCodeSubmitMapper;
    private final JudgeMqConsumeLogMapper judgeMqConsumeLogMapper;

    public JudgeResultConsumer(JudgeCodeSubmitMapper judgeCodeSubmitMapper,
                               JudgeMqConsumeLogMapper judgeMqConsumeLogMapper) {
        this.judgeCodeSubmitMapper = judgeCodeSubmitMapper;
        this.judgeMqConsumeLogMapper = judgeMqConsumeLogMapper;
    }

    @RabbitListener(queues = JudgeMqConstants.JUDGE_RESULT_QUEUE)
    public void consume(JudgeResultMessage result, Message message, Channel channel) throws IOException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        if (result == null || result.getSubmitId() == null || result.getMessageId() == null) {
            channel.basicNack(deliveryTag, false, false);
            return;
        }

        try {
            int score = 0;
            int status = STATUS_FAIL;
            String exeMsg = "判题失败";
            if (result.isSuccess()) {
                score = result.getVerdict() == 0 ? 1 : 0;
                status = score == 1 ? STATUS_PASS : STATUS_FAIL;
                exeMsg = trunc(result.getMessage(), EXE_MSG_MAX);
            } else {
                exeMsg = trunc(result.getMessage(), EXE_MSG_MAX);
            }

            updateSubmitResult(result.getSubmitId(), result.getUserId(), status, score, exeMsg);
            updateConsumeLog(result.getMessageId(), 1, null);
            channel.basicAck(deliveryTag, false);
        } catch (Exception ex) {
            updateSubmitResult(result.getSubmitId(), result.getUserId(), STATUS_FAIL, 0, trunc(ex.getMessage(), EXE_MSG_MAX));
            updateConsumeLog(result.getMessageId(), 2, trunc(ex.getMessage(), 500));
            channel.basicNack(deliveryTag, false, false);
        }
    }

    private void updateSubmitResult(Long submitId, Long userId, int status, int score, String exeMsg) {
        JudgeCodeSubmit update = new JudgeCodeSubmit();
        update.setStatus(status);
        update.setScore(score);
        update.setExeMessage(exeMsg);
        update.setUpdateBy(userId);
        update.setUpdateTime(LocalDateTime.now());
        judgeCodeSubmitMapper.update(update, new LambdaUpdateWrapper<JudgeCodeSubmit>()
                .eq(JudgeCodeSubmit::getSubmitId, submitId)
                .eq(JudgeCodeSubmit::getStatus, STATUS_PENDING));
    }

    private void updateConsumeLog(String messageId, int consumeStatus, String error) {
        JudgeMqConsumeLog update = new JudgeMqConsumeLog();
        update.setConsumeStatus(consumeStatus);
        update.setLastError(error);
        update.setUpdateTime(LocalDateTime.now());
        judgeMqConsumeLogMapper.update(update, new LambdaUpdateWrapper<JudgeMqConsumeLog>()
                .eq(JudgeMqConsumeLog::getMessageId, messageId));
    }

    private String trunc(String text, int maxLen) {
        if (text == null) {
            return null;
        }
        if (text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen) + "...";
    }
}
