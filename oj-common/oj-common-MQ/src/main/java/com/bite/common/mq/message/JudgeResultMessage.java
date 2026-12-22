package com.bite.common.mq.message;

import java.io.Serializable;

/**
 * 判题结果消息（judge-worker → 结果队列 → oj-judge 落库）。
 */
public class JudgeResultMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    private String messageId;
    private Long submitId;
    private Long userId;
    private int verdict;
    private String message;
    private boolean success;

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public Long getSubmitId() {
        return submitId;
    }

    public void setSubmitId(Long submitId) {
        this.submitId = submitId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public int getVerdict() {
        return verdict;
    }

    public void setVerdict(int verdict) {
        this.verdict = verdict;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }
}
