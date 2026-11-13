package com.hpb.cbs.config;

import com.hpb.cbs.service.StaffDirectory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

/**
 * Security configuration.
 *
 * Users are in-memory until the LDAP integration lands (CBS-1150). Customer users must have a
 * matching CUSTOMER.USERNAME row.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig extends WebSecurityConfigurerAdapter {

    /** staff users managed in the application (CBS-2519) */
    @Autowired
    private StaffDirectory staffDirectory;

    @Override
    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
        auth.inMemoryAuthentication()
                .withUser("admin").password("{noop}admin123").roles("ADMIN", "TELLER")
                .and()
                .withUser("teller1").password("{noop}teller123").roles("TELLER")
                .and()
                .withUser("teller2").password("{noop}teller123").roles("TELLER")
                .and()
                .withUser("jdoe").password("{noop}password").roles("CUSTOMER")
                .and()
                .withUser("asmith").password("{noop}password").roles("CUSTOMER")
                .and()
                .withUser("kmensah").password("{noop}password").roles("CUSTOMER")
                .and()
                .withUser("mgarcia").password("{noop}password").roles("CUSTOMER")
                .and()
                .withUser("atlasops").password("{noop}password").roles("CUSTOMER")
                .and()
                .withUser("cardnet").password("{noop}cardnet123").roles("NETWORK");
        // .withUser("batch").password("{noop}batch").roles("BATCH")  // removed with Quartz
        auth.userDetailsService(staffDirectory).passwordEncoder(staffDirectory.passwordEncoder());
    }

    @Override
    protected void configure(HttpSecurity http) throws Exception {
        http
            .csrf()
                .ignoringAntMatchers("/api/**", "/h2-console/**")
                .and()
            .headers()
                .frameOptions().sameOrigin()
                .and()
            .authorizeRequests()
                .antMatchers("/login", "/css/**", "/h2-console/**").permitAll()
                .antMatchers("/api/admin/*").hasRole("ADMIN")
                .antMatchers("/admin/**").hasRole("ADMIN")
                .antMatchers("/api/customers/**").hasAnyRole("TELLER", "ADMIN")
                .antMatchers("/api/transactions/deposit", "/api/transactions/withdraw",
                        "/api/transactions/reversals").hasAnyRole("TELLER", "ADMIN")
                .antMatchers("/teller/**").hasAnyRole("TELLER", "ADMIN")
                .antMatchers("/api/holds/**").hasAnyRole("TELLER", "ADMIN")
                .antMatchers("/api/tills/**").hasAnyRole("TELLER", "ADMIN")
                .antMatchers("/api/approvals/**").hasAnyRole("TELLER", "ADMIN")
                .antMatchers("/api/network/**").hasRole("NETWORK")
                .antMatchers("/api/**").authenticated()
                .anyRequest().authenticated()
                .and()
            .exceptionHandling()
                .defaultAuthenticationEntryPointFor(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                        new AntPathRequestMatcher("/api/**"))
                .and()
            .httpBasic()
                .and()
            .formLogin()
                .loginPage("/login")
                .defaultSuccessUrl("/dashboard", true)
                .permitAll()
                .and()
            .logout()
                .logoutSuccessUrl("/login?logout")
                .permitAll();
    }
}
