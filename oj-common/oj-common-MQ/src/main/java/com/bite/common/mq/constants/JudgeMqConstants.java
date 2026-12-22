package com.bite.common.mq.constants;

public final class JudgeMqConstants {

    private JudgeMqConstants() {
    }

    public static final String JUDGE_EXCHANGE = "oj.judge.exchange";
    public static final String JUDGE_QUEUE = "oj.judge.queue";
    public static final String JUDGE_ROUTING_KEY = "oj.judge.run";

    public static final String JUDGE_DLX_EXCHANGE = "oj.judge.dlx.exchange";
    public static final String JUDGE_DLX_QUEUE = "oj.judge.dlx.queue";
    public static final String JUDGE_DLX_ROUTING_KEY = "oj.judge.run.dlx";

    public static final String JUDGE_RESULT_EXCHANGE = "oj.judge.result.exchange";
    public static final String JUDGE_RESULT_QUEUE = "oj.judge.result.queue";
    public static final String JUDGE_RESULT_ROUTING_KEY = "oj.judge.result.run";

    public static final String JUDGE_RESULT_DLX_EXCHANGE = "oj.judge.result.dlx.exchange";
    public static final String JUDGE_RESULT_DLX_QUEUE = "oj.judge.result.dlx.queue";
    public static final String JUDGE_RESULT_DLX_ROUTING_KEY = "oj.judge.result.run.dlx";
}
