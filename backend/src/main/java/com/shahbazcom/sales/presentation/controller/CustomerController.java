package com.shahbazcom.sales.presentation.controller;

import com.shahbazcom.sales.application.service.CreateCustomerAddressCommand;
import com.shahbazcom.sales.application.service.CreateCustomerCommand;
import com.shahbazcom.sales.application.service.CustomerAddressApplicationService;
import com.shahbazcom.sales.application.service.CustomerApplicationService;
import com.shahbazcom.sales.application.service.UpdateCustomerCommand;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.presentation.dto.customer.CreateCustomerAddressRequest;
import com.shahbazcom.sales.presentation.dto.customer.CreateCustomerRequest;
import com.shahbazcom.sales.presentation.dto.customer.CustomerAddressResponse;
import com.shahbazcom.sales.presentation.dto.customer.CustomerLedgerEntryResponse;
import com.shahbazcom.sales.presentation.dto.customer.CustomerResponse;
import com.shahbazcom.sales.presentation.dto.customer.UpdateCustomerRequest;
import com.shahbazcom.sales.presentation.mapper.CustomerDtoMapper;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerApplicationService customerApplicationService;
    private final CustomerAddressApplicationService customerAddressApplicationService;

    public CustomerController(
            CustomerApplicationService customerApplicationService,
            CustomerAddressApplicationService customerAddressApplicationService) {
        this.customerApplicationService = customerApplicationService;
        this.customerAddressApplicationService = customerAddressApplicationService;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('CUSTOMER:CREATE')")
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerResponse create(@Valid @RequestBody CreateCustomerRequest request) {
        Customer customer = customerApplicationService.create(new CreateCustomerCommand(
                request.name(),
                request.contactPerson(),
                request.mobile(),
                request.whatsappNumber(),
                request.email(),
                request.taxRegistrationNo(),
                request.openingBalance(),
                request.creditLimit(),
                request.paymentTermsDays() == null ? 0 : request.paymentTermsDays(),
                request.assignedSalesmanId()));
        return CustomerDtoMapper.toResponse(customer);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('CUSTOMER:READ')")
    public CustomerResponse getById(@PathVariable UUID id) {
        return CustomerDtoMapper.toResponse(customerApplicationService.getById(id));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('CUSTOMER:READ')")
    public Page<CustomerResponse> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Boolean hasOutstandingBalance,
            Pageable pageable) {
        return customerApplicationService.list(search, hasOutstandingBalance, pageable).map(CustomerDtoMapper::toResponse);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CUSTOMER:UPDATE')")
    public CustomerResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateCustomerRequest request) {
        Customer customer = customerApplicationService.update(
                id,
                new UpdateCustomerCommand(
                        request.name(),
                        request.contactPerson(),
                        request.mobile(),
                        request.whatsappNumber(),
                        request.email(),
                        request.taxRegistrationNo(),
                        request.creditLimit(),
                        request.paymentTermsDays() == null ? 0 : request.paymentTermsDays(),
                        request.assignedSalesmanId()));
        return CustomerDtoMapper.toResponse(customer);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('CUSTOMER:UPDATE')")
    public CustomerResponse deactivate(@PathVariable UUID id) {
        return CustomerDtoMapper.toResponse(customerApplicationService.deactivate(id));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('CUSTOMER:UPDATE')")
    public CustomerResponse activate(@PathVariable UUID id) {
        return CustomerDtoMapper.toResponse(customerApplicationService.activate(id));
    }

    @PostMapping("/{id}/addresses")
    @PreAuthorize("hasAuthority('CUSTOMER:UPDATE')")
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerAddressResponse addAddress(
            @PathVariable UUID id, @Valid @RequestBody CreateCustomerAddressRequest request) {
        var address = customerAddressApplicationService.addAddress(
                id,
                new CreateCustomerAddressCommand(
                        request.addressType(),
                        request.line1(),
                        request.line2(),
                        request.city(),
                        request.state(),
                        request.postalCode(),
                        request.country(),
                        request.defaultAddress()));
        return CustomerDtoMapper.toResponse(address);
    }

    @GetMapping("/{id}/addresses")
    @PreAuthorize("hasAuthority('CUSTOMER:READ')")
    public List<CustomerAddressResponse> listAddresses(@PathVariable UUID id) {
        return customerAddressApplicationService.listAddresses(id).stream()
                .map(CustomerDtoMapper::toResponse)
                .toList();
    }

    @GetMapping("/{id}/ledger")
    @PreAuthorize("hasAuthority('LEDGER:READ')")
    public Page<CustomerLedgerEntryResponse> getLedger(@PathVariable UUID id, Pageable pageable) {
        return customerApplicationService.getLedger(id, pageable).map(CustomerDtoMapper::toResponse);
    }

    @DeleteMapping("/{id}/addresses/{addressId}")
    @PreAuthorize("hasAuthority('CUSTOMER:UPDATE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAddress(@PathVariable UUID id, @PathVariable UUID addressId) {
        customerAddressApplicationService.deleteAddress(id, addressId);
    }
}
