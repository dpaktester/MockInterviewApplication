package com.nextroundprep.user.repository;

import com.nextroundprep.user.entity.Role;
import com.nextroundprep.user.entity.RoleCode;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RoleRepository extends JpaRepository<Role, UUID> {

    Optional<Role> findByCode(RoleCode code);

    List<Role> findByCodeIn(Collection<RoleCode> codes);
}
