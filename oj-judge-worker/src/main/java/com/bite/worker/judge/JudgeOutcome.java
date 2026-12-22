package com.bite.worker.judge;

/**
 * 判题结论（verdict + 信息 + 实际输出）。
 */
public class JudgeOutcome {

    private final int verdict;
    private final String message;
    private final String actualOutput;

    public JudgeOutcome(int verdict, String message) {
        this(verdict, message, null);
    }

    public JudgeOutcome(int verdict, String message, String actualOutput) {
        this.verdict = verdict;
        this.message = message;
        this.actualOutput = actualOutput;
    }

    public int getVerdict() {
        return verdict;
    }

    public String getMessage() {
        return message;
    }

    public String getActualOutput() {
        return actualOutput;
    }
}
