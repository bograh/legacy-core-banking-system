package com.hpb.cbs.controller;

import com.hpb.cbs.dto.CustomerDto;
import com.hpb.cbs.entity.Customer;
import com.hpb.cbs.service.AccountService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.stereotype.Controller;

import java.util.List;

/**
 * Staff-only customer maintenance. (Older style controller, pre-@RestController.)
 */
@Controller
@RequestMapping("/api/customers")
public class CustomerController {

    @Autowired
    private AccountService accountService;

    @RequestMapping(method = RequestMethod.GET)
    @ResponseBody
    public List<CustomerDto> list() {
        return accountService.getAllCustomers();
    }

    @RequestMapping(value = "/{id}", method = RequestMethod.GET)
    @ResponseBody
    public CustomerDto get(@PathVariable("id") Long id) {
        return CustomerDto.fromEntity(accountService.getCustomer(id));
    }

    @RequestMapping(method = RequestMethod.POST)
    @ResponseBody
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerDto create(@RequestBody CustomerDto dto) {
        Customer c = accountService.createCustomer(dto);
        return CustomerDto.fromEntity(c);
    }
}
