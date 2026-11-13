package com.hpb.cbs.repository;

import com.hpb.cbs.entity.StaffUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StaffUserRepository extends JpaRepository<StaffUser, Long> {

    StaffUser findByUsername(String username);

    List<StaffUser> findAllByOrderByUsernameAsc();
}
