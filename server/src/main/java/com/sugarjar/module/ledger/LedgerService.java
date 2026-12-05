package com.sugarjar.module.ledger;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.sugarjar.common.BizException;
import com.sugarjar.common.ErrorCode;
import com.sugarjar.module.category.entity.Category;
import com.sugarjar.module.category.mapper.CategoryMapper;
import com.sugarjar.module.ledger.dto.LedgerView;
import com.sugarjar.module.ledger.entity.Ledger;
import com.sugarjar.module.ledger.entity.LedgerMember;
import com.sugarjar.module.ledger.mapper.LedgerMapper;
import com.sugarjar.module.ledger.mapper.LedgerMemberMapper;
import com.sugarjar.module.user.entity.AppUser;
import com.sugarjar.module.user.mapper.AppUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LedgerService {

    private final LedgerMapper ledgerMapper;
    private final LedgerMemberMapper memberMapper;
    private final CategoryMapper categoryMapper;
    private final AppUserMapper userMapper;

    /** 注册时自动创建个人账本，并复制一份系统分类。 */
    @Transactional
    public Ledger createPersonalLedger(Long userId, String name) {
        Ledger ledger = new Ledger();
        ledger.setName(name);
        ledger.setType(Ledger.TYPE_PERSONAL);
        ledger.setOwnerId(userId);
        ledger.setCurrency("CNY");
        ledger.setSettlementEnabled(false);
        ledger.setStatus(Ledger.STATUS_ACTIVE);
        ledgerMapper.insert(ledger);

        LedgerMember m = new LedgerMember();
        m.setLedgerId(ledger.getId());
        m.setUserId(userId);
        m.setRole(LedgerMember.ROLE_OWNER);
        m.setDefaultShareRatio(100);
        m.setStatus(LedgerMember.STATUS_ACTIVE);
        m.setJoinedAt(LocalDateTime.now());
        memberMapper.insert(m);

        copySystemCategories(ledger.getId());
        return ledger;
    }

    /** 我参与的账本（个人账本排最前）。 */
    public List<LedgerView> listMine(Long userId) {
        List<LedgerMember> memberships = memberMapper.selectList(Wrappers.<LedgerMember>lambdaQuery()
                .eq(LedgerMember::getUserId, userId)
                .eq(LedgerMember::getStatus, LedgerMember.STATUS_ACTIVE));
        if (memberships.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, String> roleByLedger = memberships.stream()
                .collect(Collectors.toMap(LedgerMember::getLedgerId, LedgerMember::getRole));
        return ledgerMapper.selectByIds(roleByLedger.keySet()).stream()
                .sorted(Comparator.comparing((Ledger l) -> !Ledger.TYPE_PERSONAL.equals(l.getType()))
                        .thenComparing(Ledger::getId))
                .map(l -> LedgerView.of(l, roleByLedger.get(l.getId())))
                .collect(Collectors.toList());
    }

    /** 账本详情（必须是成员）。 */
    public LedgerView detail(Long ledgerId, Long userId) {
        Ledger ledger = loadLedger(ledgerId);
        LedgerMember m = checkMember(ledger, userId);
        return LedgerView.of(ledger, m.getRole());
    }

    /**
     * 当前账本：上次切换到的账本；没切换过、或者已经不是成员（比如解绑后被移出）时，回到个人账本。
     * 一个账本都没有时返回 null。
     */
    public LedgerView current(Long userId) {
        List<LedgerView> mine = listMine(userId);
        if (mine.isEmpty()) {
            return null;
        }
        AppUser user = userMapper.selectById(userId);
        Long remembered = user != null ? user.getCurrentLedgerId() : null;
        if (remembered != null) {
            for (LedgerView v : mine) {
                if (Objects.equals(v.getId(), remembered)) {
                    return v;
                }
            }
        }
        // listMine 已经把个人账本排在最前
        return mine.get(0);
    }

    /** 切换当前账本并记住，下次登录（换设备也一样）默认打开它。 */
    @Transactional
    public LedgerView switchTo(Long userId, Long ledgerId) {
        LedgerView view = detail(ledgerId, userId);
        AppUser patch = new AppUser();
        patch.setId(userId);
        patch.setCurrentLedgerId(ledgerId);
        userMapper.updateById(patch);
        return view;
    }

    /** 校验当前用户是账本成员，返回成员记录。所有按账本取数据的接口都先调它。 */
    public LedgerMember requireMember(Long ledgerId, Long userId) {
        return checkMember(loadLedger(ledgerId), userId);
    }

    /** 写操作用：除了成员校验，还要求账本没有归档（情侣解绑后账本只读）。 */
    public LedgerMember requireWritable(Long ledgerId, Long userId) {
        Ledger ledger = loadLedger(ledgerId);
        LedgerMember m = checkMember(ledger, userId);
        if (Ledger.STATUS_ARCHIVED.equals(ledger.getStatus())) {
            throw new BizException(ErrorCode.LEDGER_READONLY);
        }
        return m;
    }

    private Ledger loadLedger(Long ledgerId) {
        Ledger ledger = ledgerMapper.selectById(ledgerId);
        if (ledger == null) {
            throw new BizException(ErrorCode.LEDGER_NOT_FOUND);
        }
        return ledger;
    }

    private LedgerMember checkMember(Ledger ledger, Long userId) {
        Long ledgerId = ledger.getId();
        LedgerMember m = memberMapper.selectOne(Wrappers.<LedgerMember>lambdaQuery()
                .eq(LedgerMember::getLedgerId, ledgerId)
                .eq(LedgerMember::getUserId, userId)
                .eq(LedgerMember::getStatus, LedgerMember.STATUS_ACTIVE));
        if (m == null) {
            throw new BizException(ErrorCode.NOT_LEDGER_MEMBER);
        }
        return m;
    }

    private void copySystemCategories(Long ledgerId) {
        List<Category> templates = categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                .isNull(Category::getLedgerId)
                .orderByAsc(Category::getId));
        Map<Long, Long> newIdByTemplateId = new HashMap<>();
        // 先复制一级，再复制二级，保证 parent_id 能对上
        for (Category t : templates.stream().filter(c -> c.getParentId() == null).collect(Collectors.toList())) {
            newIdByTemplateId.put(t.getId(), insertCopy(t, ledgerId, null));
        }
        Function<Long, Long> parentOf = newIdByTemplateId::get;
        for (Category t : templates.stream().filter(c -> c.getParentId() != null).collect(Collectors.toList())) {
            insertCopy(t, ledgerId, parentOf.apply(t.getParentId()));
        }
    }

    private Long insertCopy(Category t, Long ledgerId, Long parentId) {
        Category c = new Category();
        c.setLedgerId(ledgerId);
        c.setParentId(parentId);
        c.setType(t.getType());
        c.setCode(t.getCode());
        c.setNameZh(t.getNameZh());
        c.setNameEn(t.getNameEn());
        c.setIcon(t.getIcon());
        c.setColor(t.getColor());
        c.setSortOrder(t.getSortOrder());
        c.setHidden(false);
        categoryMapper.insert(c);
        return c.getId();
    }
}
