package com.smart.sport.repository;

import com.smart.sport.entity.FlashSale;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FlashSaleRepository extends JpaRepository<FlashSale, Integer> {

    List<FlashSale> findAllByOrderByStartAtDesc();

    /** Dang chay va sap chay, gan nhat truoc. */
    @Query("select f from FlashSale f where f.active = true and f.endAt > :now order by f.startAt, f.id")
    List<FlashSale> findCurrentAndUpcoming(Instant now, Limit limit);

    /** Moi luc chi mot nguoi duoc luu flash sale, de viec kiem tra trung lich khong bi vuot mat. */
    @Query(nativeQuery = true, value = "select 1 from (select pg_advisory_xact_lock(728301)) as locked")
    Integer lockSchedule();
}
