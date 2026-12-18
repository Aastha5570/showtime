package com.showtime;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cinemas")
public class CinemaController {
	private final CinemaRepository cinemaRepository;

	public CinemaController(CinemaRepository cinemaRepository) {
		this.cinemaRepository = cinemaRepository;
	}

	@GetMapping
	public List<CinemaSummary> getCinemas(@RequestParam(required = false) String city) {
		List<Cinema> cinemas = city == null || city.isBlank()
				? cinemaRepository.findAllByOrderByCityAscNameAsc()
				: cinemaRepository.findAllByCityIgnoreCaseOrderByNameAsc(city.trim());
		return cinemas.stream()
				.map(cinema -> new CinemaSummary(cinema.getId(), cinema.getName(), cinema.getCity(),
						cinema.getArea(), cinema.getAddress(), cinema.getLatitude(), cinema.getLongitude()))
				.toList();
	}

	public record CinemaSummary(Long id, String name, String city, String area, String address,
			BigDecimal latitude, BigDecimal longitude) {
	}
}
