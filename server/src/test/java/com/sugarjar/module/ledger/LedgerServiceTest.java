package com.sugarjar.module.ledger;

import com.sugarjar.common.BizException;
import com.sugarjar.common.ErrorCode;
import com.sugarjar.module.category.mapper.CategoryMapper;
import com.sugarjar.module.ledger.dto.LedgerView;
import com.sugarjar.module.ledger.entity.Ledger;
import com.sugarjar.module.ledger.entity.LedgerMember;
import com.sugarjar.module.ledger.mapper.LedgerMapper;
import com.sugarjar.module.ledger.mapper.LedgerMemberMapper;
import com.sugarjar.module.user.entity.AppUser;
import com.sugarjar.module.user.mapper.AppUserMapper;
import com.sugarjar.support.MybatisPlusTestSupport;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 当前账本（排期 A2）：记住上次使用的账本。 */
class LedgerServiceTest {

    private static final long USER = 100L;

    private LedgerMapper ledgerMapper;
    private LedgerMemberMapper memberMapper;
    private AppUserMapper userMapper;
    private LedgerService service;

    private final Ledger personal = ledger(1, Ledger.TYPE_PERSONAL);
    private final Ledger couple = ledger(2, Ledger.TYPE_COUPLE);

    @BeforeAll
    static void initMybatis() {
        MybatisPlusTestSupport.initEntities(LedgerMember.class, Ledger.class, AppUser.class);
    }

    @BeforeEach
    void setUp() {
        ledgerMapper = mock(LedgerMapper.class);
        memberMapper = mock(LedgerMemberMapper.class);
        userMapper = mock(AppUserMapper.class);
        service = new LedgerService(ledgerMapper, memberMapper, mock(CategoryMapper.class), userMapper);
    }

    private static Ledger ledger(long id, String type) {
        Ledger l = new Ledger();
        l.setId(id);
        l.setName(type + id);
        l.setType(type);
        l.setCurrency("CNY");
        l.setStatus(Ledger.STATUS_ACTIVE);
        return l;
    }

    private static LedgerMember member(long ledgerId) {
        LedgerMember m = new LedgerMember();
        m.setLedgerId(ledgerId);
        m.setUserId(USER);
        m.setRole(LedgerMember.ROLE_OWNER);
        m.setStatus(LedgerMember.STATUS_ACTIVE);
        return m;
    }

    private void userRemembers(Long ledgerId) {
        AppUser u = new AppUser();
        u.setId(USER);
        u.setCurrentLedgerId(ledgerId);
        when(userMapper.selectById(USER)).thenReturn(u);
    }

    private void memberOfBoth() {
        when(memberMapper.selectList(any())).thenReturn(Arrays.asList(member(2), member(1)));
        when(ledgerMapper.selectByIds(anyCollection())).thenReturn(Arrays.asList(couple, personal));
    }

    @Test
    void defaultsToPersonalLedgerWhenNothingRemembered() {
        memberOfBoth();
        userRemembers(null);
        assertThat(service.current(USER).getId()).isEqualTo(1L);
    }

    @Test
    void returnsRememberedLedger() {
        memberOfBoth();
        userRemembers(2L);
        assertThat(service.current(USER).getId()).isEqualTo(2L);
    }

    @Test
    void fallsBackToPersonalWhenNoLongerMemberOfRememberedLedger() {
        when(memberMapper.selectList(any())).thenReturn(Collections.singletonList(member(1)));
        when(ledgerMapper.selectByIds(anyCollection())).thenReturn(Collections.singletonList(personal));
        userRemembers(2L);
        assertThat(service.current(USER).getId()).isEqualTo(1L);
    }

    @Test
    void noLedgerAtAllReturnsNull() {
        when(memberMapper.selectList(any())).thenReturn(Collections.emptyList());
        assertThat(service.current(USER)).isNull();
    }

    @Test
    void switchRemembersLedgerOnTheUser() {
        when(ledgerMapper.selectById(2L)).thenReturn(couple);
        when(memberMapper.selectOne(any())).thenReturn(member(2));

        LedgerView v = service.switchTo(USER, 2L);

        assertThat(v.getId()).isEqualTo(2L);
        assertThat(v.getMyRole()).isEqualTo(LedgerMember.ROLE_OWNER);
        ArgumentCaptor<AppUser> patch = ArgumentCaptor.forClass(AppUser.class);
        verify(userMapper).updateById(patch.capture());
        assertThat(patch.getValue().getId()).isEqualTo(USER);
        assertThat(patch.getValue().getCurrentLedgerId()).isEqualTo(2L);
    }

    @Test
    void cannotSwitchToLedgerYouAreNotIn() {
        when(ledgerMapper.selectById(2L)).thenReturn(couple);
        when(memberMapper.selectOne(any())).thenReturn(null);
        BizException e = assertThrows(BizException.class, () -> service.switchTo(USER, 2L));
        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_LEDGER_MEMBER);
        verify(userMapper, never()).updateById(any(AppUser.class));
    }

    @Test
    void cannotSwitchToMissingLedger() {
        BizException e = assertThrows(BizException.class, () -> service.switchTo(USER, 404L));
        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.LEDGER_NOT_FOUND);
    }
}
