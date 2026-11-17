package com.hpb.cbs.service;

import com.hpb.cbs.dao.AccountDao;
import com.hpb.cbs.dao.AccountHoldDao;
import com.hpb.cbs.dao.CustomerDao;
import com.hpb.cbs.dao.TransactionDao;
import com.hpb.cbs.dto.AccountDTO;
import com.hpb.cbs.dto.CustomerDto;
import com.hpb.cbs.dto.OpenAccountRequest;
import com.hpb.cbs.dto.TransactionDTO;
import com.hpb.cbs.entity.Account;
import com.hpb.cbs.entity.AccountTransaction;
import com.hpb.cbs.entity.AccountType;
import com.hpb.cbs.entity.Customer;
import com.hpb.cbs.entity.TransactionType;
import com.hpb.cbs.exception.AccountNotFoundException;
import com.hpb.cbs.exception.BankingException;
import com.hpb.cbs.util.AccountNumberGenerator;
import com.hpb.cbs.util.Constants;
import com.hpb.cbs.util.DateUtil;
import com.hpb.cbs.util.FeeSchedule;
import com.hpb.cbs.util.MoneyUtil;
import com.hpb.cbs.utils.SecurityUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Account + customer operations.
 *
 * NOTE: this class has grown over the years. Customer operations were supposed to move to a
 * CustomerService in 3.0 (CBS-1250) but that never happened.
 *
 * @author rkumar
 * @author mthompson
 * @author dlee
 */
@Service
public class AccountService {

    private static final Logger log = LoggerFactory.getLogger(AccountService.class);

    @Autowired
    private AccountDao accountDao;

    @Autowired
    private CustomerDao customerDao;

    @Autowired
    private TransactionDao transactionDao;

    @Autowired
    private AccountHoldDao accountHoldDao;

    @Autowired
    private AuditService auditService;

    @Autowired
    private FeeSchedule feeSchedule;

    // ------------------------------------------------------------------ lookups

    public Account findAccount(String accountNumber) {
        Account account = accountDao.findByAccountNumber(accountNumber);
        if (account == null) {
            throw new AccountNotFoundException(accountNumber);
        }
        return account;
    }

    public Account getActiveAccount(String accountNumber) {
        Account account = findAccount(accountNumber);
        if (!account.isActive()) {
            throw new BankingException("Account " + accountNumber + " is not active (" + account.getStatus() + ")");
        }
        return account;
    }

    public List<Account> getAccountsForUser(String username) {
        return accountDao.findByCustomerUsername(username);
    }

    public List<AccountDTO> getAllAccounts() {
        List<AccountDTO> result = new ArrayList<AccountDTO>();
        for (Account a : accountDao.findAll()) {
            result.add(toDTO(a));
        }
        return result;
    }

    /** staff dashboard: one page of accounts, by account number */
    public Page<AccountDTO> getAccountsPage(int page, int size) {
        Page<Account> accounts = accountDao.findAll(PageRequest.of(page, size, Sort.by("accountNumber")));
        List<AccountDTO> result = new ArrayList<AccountDTO>();
        for (Account a : accounts.getContent()) {
            result.add(toDTO(a));
        }
        return new PageImpl<AccountDTO>(result, accounts.getPageable(), accounts.getTotalElements());
    }

    public List<AccountDTO> getAccountDTOsForUser(String username) {
        List<AccountDTO> result = new ArrayList<AccountDTO>();
        for (Account a : getAccountsForUser(username)) {
            result.add(toDTO(a));
        }
        return result;
    }

    /**
     * Balance minus active holds. For current accounts the unused overdraft is NOT included.
     */
    public BigDecimal getAvailableBalance(Account account) {
        return account.getBalance().subtract(getHeldAmount(account));
    }

    public BigDecimal getHeldAmount(Account account) {
        if (account.getId() == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal held = accountHoldDao.sumActiveHolds(account.getId());
        return held == null ? BigDecimal.ZERO : held;
    }

    /**
     * Available balance plus unused overdraft. What the customer can actually spend.
     */
    public BigDecimal getSpendingPower(Account account) {
        BigDecimal power = getAvailableBalance(account);
        if (account.getAccountType() == AccountType.CURRENT && account.getOverdraftLimit() != null) {
            power = power.add(account.getOverdraftLimit());
        }
        return power;
    }

    /**
     * Customers may only see their own accounts; staff may see everything.
     */
    public boolean canAccess(Account account) {
        if (SecurityUtils.isStaff()) {
            return true;
        }
        Customer owner = account.getCustomer();
        return owner != null && StringUtils.equals(owner.getUsername(), SecurityUtils.currentUsername());
    }

    // -------------------------------------------------------------- lifecycle

    @Transactional
    public Account openAccount(OpenAccountRequest req) {
        Customer customer = customerDao.findById(req.getCustomerId())
                .orElseThrow(() -> new BankingException("Customer not found: " + req.getCustomerId()));

        if (!"VERIFIED".equals(customer.getKycStatus())) {
            throw new BankingException("Customer KYC not verified");
        }

        AccountType type;
        try {
            type = AccountType.valueOf(req.getAccountType().toUpperCase());
        } catch (Exception e) {
            throw new BankingException("Unknown account type: " + req.getAccountType());
        }

        BigDecimal initial = req.getInitialDeposit() == null ? BigDecimal.ZERO : req.getInitialDeposit();
        if (type == AccountType.SAVINGS && initial.compareTo(Constants.MIN_OPENING_BALANCE_SAVINGS) < 0) {
            throw new BankingException("Savings accounts require a minimum opening deposit of "
                    + Constants.MIN_OPENING_BALANCE_SAVINGS);
        }

        Account account = new Account();
        account.setAccountNumber(nextAccountNumber());
        account.setAccountType(type);
        account.setCustomer(customer);
        account.setBalance(MoneyUtil.scale(initial));
        account.setOpenedDate(new Date());
        account.setCurrency(Constants.DEFAULT_CURRENCY);
        account.setStatus(Account.STATUS_ACTIVE);
        if (type == AccountType.SAVINGS) {
            account.setInterestRate(0.02);   // default product rate
            account.setOverdraftLimit(BigDecimal.ZERO);
        } else {
            account.setInterestRate(0.0);
            BigDecimal od = req.getOverdraftLimit() == null ? new BigDecimal("500.00") : req.getOverdraftLimit();
            if (od.compareTo(new BigDecimal("5000")) > 0) {
                throw new BankingException("Overdraft limit above 5000 requires credit approval");
            }
            account.setOverdraftLimit(MoneyUtil.scale(od));
        }
        account = accountDao.save(account);

        if (initial.signum() > 0) {
            AccountTransaction t = new AccountTransaction();
            t.setAccount(account);
            t.setTxnType(TransactionType.DEPOSIT);
            t.setAmount(MoneyUtil.scale(initial));
            t.setBalanceAfter(account.getBalance());
            t.setDescription("Opening deposit");
            t.setReference("OPN" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
            t.setCreatedAt(new Date());
            t.setCreatedBy(SecurityUtils.currentUsername());
            t.setChannel(Constants.CHANNEL_BRANCH);
            transactionDao.save(t);
        }

        auditService.log("ACCOUNT_OPENED", "ACCOUNT", account.getId(),
                "Opened " + type + " account " + account.getAccountNumber() + " for " + customer.getCustomerNumber());
        log.info("Opened account {} for customer {}", account.getAccountNumber(), customer.getCustomerNumber());
        return account;
    }

    @Transactional
    public void freezeAccount(String accountNumber, String reason) {
        Account account = findAccount(accountNumber);
        account.setStatus(Account.STATUS_FROZEN);
        accountDao.save(account);
        auditService.log("ACCOUNT_FROZEN", "ACCOUNT", account.getId(), reason);
    }

    /**
     * Executed after maker-checker approval (see AccountServicingService).
     */
    @Transactional
    public void unfreezeAccount(String accountNumber, String reason) {
        Account account = findAccount(accountNumber);
        if (!Account.STATUS_FROZEN.equals(account.getStatus())) {
            throw new BankingException("Account " + accountNumber + " is not frozen");
        }
        account.setStatus(Account.STATUS_ACTIVE);
        accountDao.save(account);
        auditService.log("ACCOUNT_UNFROZEN", "ACCOUNT", account.getId(), reason);
    }

    @Transactional
    public void closeAccount(String accountNumber) {
        Account account = findAccount(accountNumber);
        if (account.getBalance().compareTo(BigDecimal.ZERO) != 0) {
            throw new BankingException("Account balance must be zero before closing");
        }
        account.setStatus(Account.STATUS_CLOSED);
        accountDao.save(account);
        auditService.log("ACCOUNT_CLOSED", "ACCOUNT", account.getId(), "Closed by " + SecurityUtils.currentUsername());
    }

    /**
     * Executed after maker-checker approval (see ApprovalService).
     */
    @Transactional
    public void changeOverdraftLimit(String accountNumber, BigDecimal newLimit) {
        Account account = findAccount(accountNumber);
        if (account.getAccountType() != AccountType.CURRENT) {
            throw new BankingException("Overdraft only available on current accounts");
        }
        if (newLimit == null || newLimit.signum() < 0) {
            throw new BankingException("Invalid overdraft limit");
        }
        BigDecimal old = account.getOverdraftLimit();
        account.setOverdraftLimit(MoneyUtil.scale(newLimit));
        accountDao.save(account);
        auditService.log("OVERDRAFT_CHANGED", "ACCOUNT", account.getId(), old + " -> " + newLimit);
    }

    private String nextAccountNumber() {
        String number = AccountNumberGenerator.generate();
        int attempts = 0;
        while (accountDao.existsByAccountNumber(number)) {
            if (++attempts > 10) {
                throw new BankingException("Could not allocate account number");
            }
            number = AccountNumberGenerator.generate();
        }
        return number;
    }

    // -------------------------------------------------------------- customers

    public List<CustomerDto> getAllCustomers() {
        List<CustomerDto> list = new ArrayList<CustomerDto>();
        for (Customer c : customerDao.findAll()) {
            list.add(CustomerDto.fromEntity(c));
        }
        return list;
    }

    public Customer getCustomer(Long id) {
        return customerDao.findById(id).orElseThrow(() -> new BankingException("Customer not found: " + id));
    }

    public List<CustomerDto> searchCustomers(String q) {
        List<CustomerDto> list = new ArrayList<CustomerDto>();
        if (StringUtils.isBlank(q)) {
            return list;
        }
        String term = q.trim();
        for (Customer c : customerDao.findAll()) {
            if (StringUtils.containsIgnoreCase(c.getFullName(), term)
                    || StringUtils.equalsIgnoreCase(c.getCustomerNumber(), term)
                    || StringUtils.containsIgnoreCase(c.getEmail(), term)) {
                list.add(CustomerDto.fromEntity(c));
            }
        }
        return list;
    }

    public Customer findCustomerByUsername(String username) {
        return customerDao.findByUsername(username);
    }

    @Transactional
    public Customer createCustomer(CustomerDto dto) {
        if (StringUtils.isBlank(dto.getFirstName())) {
            throw new BankingException("First name is required");
        }
        if (dto.getUsername() != null && customerDao.findByUsername(dto.getUsername()) != null) {
            throw new BankingException("Username already taken");
        }
        Customer c = new Customer();
        c.setCustomerNumber(AccountNumberGenerator.generateCustomerNumber());
        c.setFirstName(dto.getFirstName());
        c.setLastName(dto.getLastName());
        c.setEmail(dto.getEmail());
        c.setPhone(dto.getPhone());
        c.setUsername(dto.getUsername());
        c.setKycStatus(dto.getKycStatus() == null ? "PENDING" : dto.getKycStatus());
        c.setCreatedDate(new Date());
        c = customerDao.save(c);
        auditService.log("CUSTOMER_CREATED", "CUSTOMER", c.getId(), c.getCustomerNumber());
        return c;
    }

    // ------------------------------------------------------- history / views

    public List<TransactionDTO> getRecentTransactions(String accountNumber) {
        Account account = findAccount(accountNumber);
        List<TransactionDTO> list = new ArrayList<TransactionDTO>();
        for (AccountTransaction t : transactionDao.findTop20ByAccountIdOrderByCreatedAtDesc(account.getId())) {
            list.add(TransactionDTO.from(t));
        }
        return list;
    }

    /**
     * Used by the dashboard "what if" overdraft preview.
     */
    public BigDecimal estimateOverdraftFee(Account account, BigDecimal withdrawal) {
        BigDecimal after = account.getBalance().subtract(withdrawal);
        if (after.signum() >= 0) {
            return BigDecimal.ZERO;
        }
        if (feeSchedule != null && feeSchedule.getOverdraftFee() != null) {
            return feeSchedule.getOverdraftFee();
        }
        return new BigDecimal("35.00");
    }

    public AccountDTO toDTO(Account a) {
        AccountDTO dto = new AccountDTO();
        dto.setAccountNumber(a.getAccountNumber());
        dto.setAccountType(a.getAccountType().name());
        dto.setBalance(a.getBalance());
        dto.setHeldAmount(getHeldAmount(a));
        dto.setAvailableBalance(getAvailableBalance(a));
        dto.setFormattedBalance(MoneyUtil.format(a.getBalance()));
        dto.setOverdraftLimit(a.getOverdraftLimit());
        dto.setInterestRate(a.getInterestRate());
        dto.setCurrency(a.getCurrency());
        dto.setStatus(a.getStatus());
        dto.setOpenedDate(DateUtil.format(a.getOpenedDate()));
        if (a.getCustomer() != null) {
            dto.setOwnerName(a.getCustomer().getFullName());
            dto.setCustomerNumber(a.getCustomer().getCustomerNumber());
        }
        return dto;
    }

    // public AccountDTO toDTOLegacy(Account a) {
    //     AccountDTO dto = new AccountDTO();
    //     BeanUtils.copyProperties(a, dto);
    //     dto.setBalance(a.getBalance().setScale(2));
    //     return dto;
    // }
}
