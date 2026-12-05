package com.phonestore.inventory.migration;

import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class PurchaseReceiptSupplierRemovalMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public PurchaseReceiptSupplierRemovalMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<ColumnDefinition> columns = jdbcTemplate.query(
                """
                        select column_type, is_nullable
                        from information_schema.columns
                        where table_schema = database()
                          and table_name = 'purchase_receipts'
                          and column_name = 'supplier_id'
                        """,
                (resultSet, rowNumber) -> new ColumnDefinition(
                        resultSet.getString("column_type"),
                        "YES".equalsIgnoreCase(resultSet.getString("is_nullable"))));

        if (columns.isEmpty() || columns.get(0).nullable()) {
            return;
        }

        jdbcTemplate.execute(
                "alter table purchase_receipts modify column supplier_id "
                        + columns.get(0).columnType()
                        + " null");
    }

    private record ColumnDefinition(String columnType, boolean nullable) {
    }
}
