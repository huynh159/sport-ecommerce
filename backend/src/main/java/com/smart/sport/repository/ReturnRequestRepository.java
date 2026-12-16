package com.smart.sport.repository;

import com.smart.sport.entity.ReturnRequest;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReturnRequestRepository extends JpaRepository<ReturnRequest, Integer> {

    Optional<ReturnRequest> findByOrderId(Integer orderId);

    List<ReturnRequest> findByOrderIdIn(Collection<Integer> orderIds);
}
