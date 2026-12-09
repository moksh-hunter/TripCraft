package com.tripcraft.personalization;

import java.util.Optional;
import org.springframework.data.repository.Repository;

interface PreferenceRepository extends Repository<TravelPreference, Long> {
    Optional<TravelPreference> findById(long owner);
    TravelPreference save(TravelPreference record);
}
