package com.shahbazcom.sales.presentation.dto.settings;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateCompanySettingsRequest(
        @NotBlank String companyName,
        String headOfficeAddress,
        String factoryAddress,
        String taxRegistrationNo,
        @NotBlank String defaultCurrency,
        @NotBlank String invoicePrefix,
        @Size(max = 2_000_000, message = "Logo image is too large (max ~1.5MB)")
                @Pattern(regexp = "^data:image/(png|jpeg);base64,.+", message = "Logo must be a PNG or JPEG data URI")
                String logoDataUri,
        @Email(message = "Admin notification email must be a valid email address") String adminNotificationEmail) {}
