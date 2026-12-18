package com.showtime;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class EventDataInitializer implements CommandLineRunner {
	private final EventRepository eventRepository;
	private final CinemaRepository cinemaRepository;

	public EventDataInitializer(EventRepository eventRepository, CinemaRepository cinemaRepository) {
		this.eventRepository = eventRepository;
		this.cinemaRepository = cinemaRepository;
	}

	@Override
	public void run(String... args) {
		List<Cinema> cinemas = seedCinemas();
		LocalDateTime now = LocalDateTime.now();
		if (eventRepository.count() == 0) {
			eventRepository.saveAll(List.of(
				new Event("The Weeknd: After Hours Til Dawn", "Concerts", "DY Patil Stadium", "Mumbai",
						now.plusDays(12).withHour(19).withMinute(30), new BigDecimal("2499"),
						"https://images.unsplash.com/photo-1501386761578-eac5c94b800a?auto=format&fit=crop&w=1200&q=85",
						"An unforgettable night of stadium-sized anthems, spectacular visuals and all the hits you know by heart.",
						120, true),
				new Event("Sunburn Festival 2026", "Festivals", "Mahalaxmi Race Course", "Mumbai",
						now.plusDays(24).withHour(16).withMinute(0), new BigDecimal("3499"),
						"https://images.unsplash.com/photo-1459749411175-04bf5292ceea?auto=format&fit=crop&w=1200&q=85",
						"Three stages, world-class electronic music and one incredible weekend under the open sky.",
						120, true),
				new Event("Prateek Kuhad: Silhouettes Tour", "Concerts", "Phoenix Marketcity", "Bengaluru",
						now.plusDays(8).withHour(19).withMinute(0), new BigDecimal("1499"),
						"https://images.unsplash.com/photo-1516280440614-37939bbacd81?auto=format&fit=crop&w=1200&q=85",
						"An intimate live set filled with heartfelt lyrics, indie favourites and brand-new music.",
						120, false),
				new Event("The Great Indian Comedy Night", "Comedy", "NCPA, Nariman Point", "Mumbai",
						now.plusDays(5).withHour(20).withMinute(0), new BigDecimal("799"),
						"https://images.unsplash.com/photo-1585699324551-f6c309eedeca?auto=format&fit=crop&w=1200&q=85",
						"Get ready for a laugh-out-loud evening with some of India's sharpest stand-up comics.",
						120, false),
				new Event("Indian Super League: Mumbai City FC", "Sports", "Mumbai Football Arena", "Mumbai",
						now.plusDays(15).withHour(19).withMinute(30), new BigDecimal("999"),
						"https://images.unsplash.com/photo-1522778119026-d647f0596c20?auto=format&fit=crop&w=1200&q=85",
						"Feel every tackle, chant and goal as the Islanders take on their fiercest rivals.",
						120, false)));
		} else {
			List<Event> existingMovies = eventRepository.findAllByCategoryIgnoreCase("Movies");
			for (Event event : existingMovies) {
				if (event.getCinema() == null) {
					cinemaRepository.findByNameIgnoreCaseAndCityIgnoreCase(
							event.getVenue().split(",")[0].trim(), event.getCity()).ifPresent(event::setCinema);
				}
			}
			eventRepository.saveAll(existingMovies);
		}

		List<String> movieTitles = List.of(
				"Dune: Part Two — IMAX",
				"Interstellar — Re-Release",
				"Spider-Man: Across the Spider-Verse",
				"The Grand Budapest Hotel");
		List<String> movieDescriptions = List.of(
				"Experience a cinematic spectacle on the big screen with immersive surround sound.",
				"A special big-screen re-release for an unforgettable science-fiction adventure.",
				"An animated multiverse adventure, back in cinemas for a limited run.",
				"A stylish comedy-drama screening in a premium cinema experience.");
		List<String> cinemaImages = List.of(
				"https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=1200&q=85",
				"https://images.unsplash.com/photo-1517604931442-7e0c8ed2963c?auto=format&fit=crop&w=1200&q=85",
				"https://images.unsplash.com/photo-1478720568477-152d9b164e26?auto=format&fit=crop&w=1200&q=85",
				"https://images.unsplash.com/photo-1440404653325-ab127d49abc1?auto=format&fit=crop&w=1200&q=85");
		for (Cinema cinema : cinemas) {
			long existingScreenings = eventRepository.countByCinemaIdAndCategoryIgnoreCase(cinema.getId(), "Movies");
			if (existingScreenings >= 3) {
				continue;
			}
			List<Event> screenings = new ArrayList<>();
			for (int index = Math.toIntExact(existingScreenings); index < 3; index++) {
				screenings.add(new Event(movieTitles.get(index), "Movies",
						cinema.getName() + ", " + cinema.getArea(), cinema.getCity(),
						now.plusDays(index + 1).withHour(17 + index).withMinute(15),
						new BigDecimal(index == 0 ? "550" : index == 1 ? "420" : "380"),
						cinemaImages.get(index), movieDescriptions.get(index), 120, index == 0, cinema));
			}
			eventRepository.saveAll(screenings);
		}
	}

	private List<Cinema> seedCinemas() {
		if (cinemaRepository.count() == 0) {
			cinemaRepository.saveAll(List.of(
					new Cinema("PVR ICON", "Mumbai", "Andheri", "Infiniti Mall, New Link Road",
							new BigDecimal("19.1407000"), new BigDecimal("72.8330000")),
					new Cinema("INOX R-City", "Mumbai", "Ghatkopar", "R City Mall, LBS Marg",
							new BigDecimal("19.0995000"), new BigDecimal("72.9165000")),
					new Cinema("Cinépolis Seawoods", "Mumbai", "Navi Mumbai", "Seawoods Grand Central Mall",
							new BigDecimal("19.0177000"), new BigDecimal("73.0180000")),
					new Cinema("PVR Koramangala", "Bengaluru", "Koramangala", "Forum Mall, Hosur Road",
							new BigDecimal("12.9348000"), new BigDecimal("77.6113000")),
					new Cinema("INOX Garuda Mall", "Bengaluru", "Ashok Nagar", "Garuda Mall, Magrath Road",
							new BigDecimal("12.9703000"), new BigDecimal("77.6099000"))));
		}
		return cinemaRepository.findAllByOrderByCityAscNameAsc();
	}
}
