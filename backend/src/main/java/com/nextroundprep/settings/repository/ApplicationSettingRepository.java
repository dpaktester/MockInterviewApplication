package com.nextroundprep.settings.repository;

import com.nextroundprep.settings.entity.ApplicationSetting;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationSettingRepository extends JpaRepository<ApplicationSetting, UUID> {

    Optional<ApplicationSetting> findByKey(String key);

    List<ApplicationSetting> findAllByOrderByCategoryAscKeyAsc();

    List<ApplicationSetting> findByCategoryOrderByKeyAsc(String category);
}
