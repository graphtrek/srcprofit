package co.grtk.srcprofit.repository;

import co.grtk.srcprofit.entity.StockTradeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StockTradeRepository extends JpaRepository<StockTradeEntity, Long> {

    List<StockTradeEntity> findByConid(Long conid);
}
