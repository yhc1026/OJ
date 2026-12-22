-- =====================================================================
-- 「两数之和」(Two Sum) 题目初始化脚本
-- 用途：为判题功能跑通，插入题目本身 + 判题所需代码，共 5 个测试样例
--
-- 依赖：需先执行 init-oj.sql 创建 tb_question 表
-- 执行：mysql -u<user> -p<pass> --default-character-set=utf8mb4 oj < init-two-sum-question.sql
--
-- 判题拼接约定（与 JudgeExecutor / FriendJudgeServiceImpl 对齐）：
--   Main.java    = userCode + "\n\n" + main_method
--   input.txt    = question_case  （原样作为标准输入）
--   expected.txt = expected_result（原样作为期望输出）
--   userCode 为「class Solution」非 public 类；main_method 为「public class Main」
--
-- 可直接提交 default_code 跑通判题流程；参考答案（HashMap 解法）见文件末尾注释。
-- =====================================================================

SET NAMES utf8mb4;

-- 1. 扩展 main_method 字段：两数之和的 main 方法需循环读取数组，超过原 VARCHAR(256)
ALTER TABLE tb_question
    MODIFY COLUMN main_method TEXT NOT NULL COMMENT 'main方法';

-- 2. 插入题目（question_id 固定为 1001，重复执行幂等）
INSERT INTO tb_question (
    question_id,
    title,
    difficulty,
    time_limit,
    space_limit,
    content,
    question_case,
    default_code,
    main_method,
    expected_result
) VALUES (
    1001,
    '两数之和',
    0,          -- 难度 0=easy
    1000,       -- 时间限制（毫秒）
    262144,     -- 空间限制（KB，256MB）
'给定一个整数数组 nums 和一个整数目标值 target，请你在该数组中找出和为目标值 target 的那两个整数，并返回它们的数组下标。

你可以假设每种输入只会对应一个答案，且同一个元素不能使用两次。答案可以按任意顺序返回。

输入格式（每行一组测试数据）：
n target a1 a2 ... an
其中 n 为数组长度，target 为目标值，后面 n 个整数为数组元素。

输出格式：每行输出两个整数（空格分隔），表示满足条件的两个下标。

示例：
输入：4 9 2 7 11 15
输出：0 1
解释：nums[0] + nums[1] = 2 + 7 = 9，返回下标 [0, 1]。',
'4 9 2 7 11 15
3 6 3 2 4
2 6 3 3
4 10 2 5 5 11
4 0 0 4 3 0',
'import java.util.*;

class Solution {
    public int[] twoSum(int[] nums, int target) {
        // 在这里编写你的代码
        return new int[]{0, 1};
    }
}',
'public class Main {
    public static void main(String[] args) {
        java.util.Scanner sc = new java.util.Scanner(System.in);
        while (sc.hasNextInt()) {
            int n = sc.nextInt();
            int target = sc.nextInt();
            int[] nums = new int[n];
            for (int i = 0; i < n; i++) {
                nums[i] = sc.nextInt();
            }
            int[] ans = new Solution().twoSum(nums, target);
            System.out.println(ans[0] + " " + ans[1]);
        }
        sc.close();
    }
}',
'0 1
1 2
0 1
1 2
0 3'
)
ON DUPLICATE KEY UPDATE
    title = VALUES(title),
    difficulty = VALUES(difficulty),
    time_limit = VALUES(time_limit),
    space_limit = VALUES(space_limit),
    content = VALUES(content),
    question_case = VALUES(question_case),
    default_code = VALUES(default_code),
    main_method = VALUES(main_method),
    expected_result = VALUES(expected_result);

-- 3. 验证：预期输出 1 行
SELECT question_id, title, difficulty FROM tb_question WHERE question_id = 1001;

-- =====================================================================
-- 参考答案（HashMap 解法，可 AC 全部 5 个样例）：
--
-- import java.util.*;
--
-- class Solution {
--     public int[] twoSum(int[] nums, int target) {
--         Map<Integer, Integer> map = new HashMap<>();
--         for (int i = 0; i < nums.length; i++) {
--             int need = target - nums[i];
--             if (map.containsKey(need)) {
--                 return new int[]{map.get(need), i};
--             }
--             map.put(nums[i], i);
--         }
--         return new int[]{0, 0};
--     }
-- }
-- =====================================================================
