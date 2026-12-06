package com.phonestore.support.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.phonestore.support.model.SupportMessage;

public interface SupportMessageRepository extends JpaRepository<SupportMessage, Long> {

    @EntityGraph(attributePaths = {"customer", "sender"})
    List<SupportMessage> findByCustomerIdOrderByCreatedAtAsc(Long customerId);

    @EntityGraph(attributePaths = {"customer", "sender"})
    List<SupportMessage> findAllByOrderByCreatedAtDesc();

    @Modifying
    @Query("update SupportMessage m set m.readByCustomer = true where m.customer.id = :customerId and m.readByCustomer = false")
    void markReadByCustomer(@Param("customerId") Long customerId);

    @Modifying
    @Query("update SupportMessage m set m.readByAdmin = true where m.customer.id = :customerId and m.readByAdmin = false")
    void markReadByAdmin(@Param("customerId") Long customerId);
}
