package com.shahbazcom.sales.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UuidGenerator;

/**
 * Single-row settings table (V7 migration) - the PDF/receipt header reads whichever row
 * CompanySettingsRepository.findFirst() returns. V12 seeds exactly one row so PDF generation
 * always has something to render; CompanySettingsController (a later pass) exposes a real
 * get/update API over it.
 */
@Entity
@Table(name = "company_settings")
@Getter
@Setter
@NoArgsConstructor
@EqualsAndHashCode(of = "id")
public class CompanySettings extends Auditable {

    @Id
    @UuidGenerator
    private UUID id;

    @Column(name = "company_name", nullable = false, length = 200)
    private String companyName;

    /** @deprecated superseded by {@link #headOfficeAddress}/{@link #factoryAddress} (V20) - kept
     * for backward-compatible reads only, no longer written by the Settings UI or rendered on
     * invoices. */
    @Deprecated
    @Column(length = 500)
    private String address;

    @Column(name = "head_office_address", length = 500)
    private String headOfficeAddress;

    @Column(name = "factory_address", length = 500)
    private String factoryAddress;

    @Column(name = "tax_registration_no", length = 100)
    private String taxRegistrationNo;

    @Column(name = "default_currency", nullable = false, length = 10)
    private String defaultCurrency = "USD";

    @Column(name = "invoice_prefix", nullable = false, length = 20)
    private String invoicePrefix = "INV";

    /** A base64 data URI (e.g. "data:image/png;base64,...") - see V15 migration. */
    @Column(name = "logo_data_uri", columnDefinition = "TEXT")
    private String logoDataUri;

    /** Gets a copy of manually-resent invoice emails - see V16 migration. */
    @Column(name = "admin_notification_email", length = 255)
    private String adminNotificationEmail;
}
