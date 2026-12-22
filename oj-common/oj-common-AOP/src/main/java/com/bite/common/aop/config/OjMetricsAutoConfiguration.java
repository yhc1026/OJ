package com.bite.common.aop.config;

import com.bite.common.aop.metrics.FriendUserActionsMetricsAspect;
import com.bite.common.aop.metrics.JudgeSandboxMetricsAspect;
import com.bite.common.aop.metrics.SystemUserActionsMetricsAspect;
import com.bite.common.aop.metrics.XxlJobMetricsAspect;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.actuate.autoconfigure.metrics.MetricsAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

/**
 * 自动装配类，避免在每一个切面中反复写入@Component/@Bean这些玩意，把公共的 Bean 统一注册。
 * 唯一的作用就是声明注册下面的四个bean
 * */
@AutoConfiguration
@AutoConfigureAfter(MetricsAutoConfiguration.class)
@EnableAspectJAutoProxy
public class OjMetricsAutoConfiguration {

    @Bean
    @ConditionalOnClass(name = "com.bite.system.controller.SysUserController")
    public SystemUserActionsMetricsAspect systemUserActionsMetricsAspect(MeterRegistry registry) {
        return new SystemUserActionsMetricsAspect(registry);
    }

    @Bean
    @ConditionalOnClass(name = "com.bite.friend.controller.UserOperationController")
    public FriendUserActionsMetricsAspect friendUserActionsMetricsAspect(MeterRegistry registry) {
        return new FriendUserActionsMetricsAspect(registry);
    }

    @Bean
    @ConditionalOnClass(name = "com.bite.judge.sandbox.RunAndOutput")
    public JudgeSandboxMetricsAspect judgeSandboxMetricsAspect(MeterRegistry registry) {
        return new JudgeSandboxMetricsAspect(registry);
    }

    /**
     * 仅当 classpath 存在 XXL-JOB 注解时注册，避免其他服务加载该切面。
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "com.xxl.job.core.handler.annotation.XxlJob")
    static class XxlJobMetricsConfiguration {

        @Bean
        public XxlJobMetricsAspect xxlJobMetricsAspect(MeterRegistry registry) {
            return new XxlJobMetricsAspect(registry);
        }
    }
}
