package com.hpb.cbs.utils;

import com.hpb.cbs.entity.Customer;
import com.hpb.cbs.util.Constants;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

public class SecurityUtils {

    public static String currentUsername() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) {
            return Constants.SYSTEM_USER;
        }
        return auth.getName();
    }

    public static boolean hasRole(String role) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return false;
        }
        for (GrantedAuthority a : auth.getAuthorities()) {
            if (a.getAuthority().equals("ROLE_" + role)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isStaff() {
        return hasRole("TELLER") || hasRole("ADMIN");
    }

    /**
     * Staff may act on any customer; customers only on themselves.
     */
    public static boolean canActFor(Customer customer) {
        if (isStaff()) {
            return true;
        }
        return customer != null && customer.getUsername() != null
                && customer.getUsername().equals(currentUsername());
    }
}
