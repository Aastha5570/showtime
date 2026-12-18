package com.showtime;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CinemaRepository extends JpaRepository<Cinema, Long> {
	List<Cinema> findAllByOrderByCityAscNameAsc();

	List<Cinema> findAllByCityIgnoreCaseOrderByNameAsc(String city);

	Optional<Cinema> findByNameIgnoreCaseAndCityIgnoreCase(String name, String city);
}
