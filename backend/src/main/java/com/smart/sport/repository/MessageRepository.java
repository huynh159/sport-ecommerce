package com.smart.sport.repository;

import com.smart.sport.entity.Message;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface MessageRepository extends JpaRepository<Message, Integer> {

    @Query("select m from Message m join fetch m.sender where m.customerId = :customerId order by m.createdAt, m.id")
    List<Message> findConversation(Integer customerId);

    /** Tin nhan moi nhat cua tung khach, moi nhat truoc. */
    @Query(nativeQuery = true, value = """
            select * from (
                select distinct on (customer_id) * from messages where customer_id is not null
                order by customer_id, created_at desc, id desc
            ) latest order by created_at desc, id desc""")
    List<Message> findLatestPerCustomer();

    /** Cua hang (bat ky ai) da doc tin cua khach. */
    @Modifying
    @Query("""
            update Message m set m.status = 'SEEN'
            where m.customerId = :customerId and m.senderId = :customerId and m.status = 'SENT'""")
    int markSeenByShop(Integer customerId);

    /** Khach da doc tin cua cua hang. */
    @Modifying
    @Query("""
            update Message m set m.status = 'SEEN'
            where m.customerId = :customerId and m.senderId <> :customerId and m.status = 'SENT'""")
    int markSeenByCustomer(Integer customerId);

    @Query("select count(m) from Message m where m.senderId = m.customerId and m.status = 'SENT'")
    long countUnreadByShop();

    @Query("""
            select count(m) from Message m
            where m.customerId = :customerId and m.senderId <> :customerId and m.status = 'SENT'""")
    long countUnreadByCustomer(Integer customerId);
}
