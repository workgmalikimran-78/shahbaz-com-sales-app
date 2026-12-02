package com.shahbazcom.sales.domain.model;

import com.shahbazcom.sales.domain.model.enums.WarehouseStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

// No @Version: the warehouses table (V3 migration) has no `version` column - master data
// with negligible concurrent-edit risk, unlike customers/products.
@Entity
@Table(name = "warehouses")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(of = "id")
public class Warehouse extends Auditable {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String address;

    @Column(name = "is_default", nullable = false)
    private boolean defaultWarehouse = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WarehouseStatus status = WarehouseStatus.ACTIVE;
}
