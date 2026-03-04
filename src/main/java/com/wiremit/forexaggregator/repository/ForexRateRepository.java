package com.wiremit.forexaggregator.repository;

import com.wiremit.forexaggregator.entity.ForexRate;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ForexRateRepository extends JpaRepository<ForexRate, Long> {
    
    @Query("SELECT fr FROM ForexRate fr WHERE fr.currencyPair = :currencyPair ORDER BY fr.createdAt DESC")
    List<ForexRate> findByCurrencyPairOrderByCreatedAtDesc(@Param("currencyPair") String currencyPair, Pageable pageable);
    
    @Query("SELECT fr FROM ForexRate fr WHERE fr.currencyPair = :currencyPair ORDER BY fr.createdAt DESC LIMIT 1")
    Optional<ForexRate> findLatestByCurrencyPair(@Param("currencyPair") String currencyPair);
    
    @Query("SELECT fr FROM ForexRate fr WHERE fr.createdAt BETWEEN :startDate AND :endDate ORDER BY fr.createdAt DESC")
    List<ForexRate> findByCreatedAtBetweenOrderByCreatedAtDesc(@Param("startDate") LocalDateTime startDate, 
                                                               @Param("endDate") LocalDateTime endDate);
    
    @Query("SELECT DISTINCT fr.currencyPair FROM ForexRate fr")
    List<String> findAllCurrencyPairs();
    
    @Query("SELECT fr FROM ForexRate fr WHERE fr.currencyPair IN :currencyPairs ORDER BY fr.createdAt DESC")
    List<ForexRate> findLatestRatesForPairs(@Param("currencyPairs") List<String> currencyPairs, Pageable pageable);
}