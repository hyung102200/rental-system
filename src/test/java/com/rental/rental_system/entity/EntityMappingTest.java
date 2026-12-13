package com.rental.rental_system.entity;

import com.rental.rental_system.entity.enums.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class EntityMappingTest {

    @Autowired EntityManager em;

    @Test
    void persistAndFlowAgainstRealMySql() {
        User admin = User.builder().employeeNo("T-ADMIN").password("x").name("テスト管理者").email("ta@example.com").role(Role.ADMIN).build();
        User user = User.builder().employeeNo("T-USER").password("x").name("テスト社員").email("tu@example.com").build();
        Category cat = Category.builder().name("テスト分類").sortOrder(99).build();
        Equipment eq = Equipment.builder().category(cat).managementNo("T-001").name("テスト備品").build();
        em.persist(admin); em.persist(user); em.persist(cat); em.persist(eq);
        Rental r = Rental.builder().equipment(eq).user(user).startDate(LocalDate.now().minusDays(5)).dueDate(LocalDate.now().minusDays(1)).purpose("検証").build();
        em.persist(r);
        em.flush(); em.clear();

        Rental found = em.find(Rental.class, r.getId());
        assertThat(found.getStatus()).isEqualTo(RentalStatus.REQUESTED);
        assertThat(found.getCreatedAt()).isNotNull();
        assertThatThrownBy(found::rent).isInstanceOf(IllegalStateException.class).hasMessageContaining("承認済み");
        found.approve(em.find(User.class, admin.getId()));
        found.rent();
        em.flush(); em.clear();

        Rental rented = em.find(Rental.class, r.getId());
        assertThat(rented.getStatus()).isEqualTo(RentalStatus.RENTED);
        assertThat(rented.isOverdue()).isTrue();
        assertThat(rented.getProcessedBy().getName()).isEqualTo("テスト管理者");
        assertThatThrownBy(rented::cancel).isInstanceOf(IllegalStateException.class);
        rented.returnEquipment();
        assertThat(rented.isOverdue()).isFalse();
        em.flush();

        User u = em.find(User.class, user.getId());
        assertThat(u.isEnabled()).isTrue();
        assertThat(u.getRole()).isEqualTo(Role.USER);

        Equipment e = em.find(Equipment.class, eq.getId());
        assertThat(e.isRentable()).isTrue();
        e.delete();
        em.flush();
        assertThat(e.isRentable()).isFalse();
        assertThatThrownBy(e::delete).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void readSampleData() {
        // data.sql のサンプル（enabled=TRUE/ VARCHAR status）が読めること
        var list = em.createQuery("select r from Rental r join fetch r.equipment where r.status = :s", Rental.class)
                .setParameter("s", RentalStatus.RENTED).getResultList();
        assertThat(list).anyMatch(Rental::isOverdue);
    }

    @Test
    void rejectAndCancelRules() {
        User admin = User.builder().employeeNo("A").password("x").name("a").email("a@x").role(Role.ADMIN).build();
        User user = User.builder().employeeNo("U").password("x").name("u").email("u@x").build();
        Rental r = Rental.builder().startDate(LocalDate.now()).dueDate(LocalDate.now().plusDays(1)).purpose("p").build();
        assertThatThrownBy(() -> r.approve(user)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> r.reject(admin, " ")).isInstanceOf(IllegalArgumentException.class);
        r.reject(admin, "在庫不足");
        assertThat(r.getStatus()).isEqualTo(RentalStatus.REJECTED);
        assertThatThrownBy(r::cancel).isInstanceOf(IllegalStateException.class);

        Rental r2 = Rental.builder().startDate(LocalDate.now()).dueDate(LocalDate.now()).purpose("p").build();
        r2.approve(admin);
        r2.cancel();
        assertThat(r2.getStatus()).isEqualTo(RentalStatus.CANCELED);

        assertThatThrownBy(() -> Rental.builder().startDate(LocalDate.now()).dueDate(LocalDate.now().minusDays(1)).build())
                .isInstanceOf(IllegalArgumentException.class);
    }
}
