package com.showtime;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "events")
public class Event {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 140)
	private String title;

	@Column(nullable = false, length = 40)
	private String category;

	@Column(nullable = false, length = 140)
	private String venue;

	@Column(nullable = false, length = 80)
	private String city;

	@Column(name = "starts_at", nullable = false)
	private LocalDateTime startsAt;

	@Column(nullable = false, precision = 10, scale = 2)
	private BigDecimal price;

	@Column(name = "image_url", nullable = false, length = 500)
	private String imageUrl;

	@Column(nullable = false, length = 1200)
	private String description;

	@Column(nullable = false)
	private int capacity;

	@Column(nullable = false)
	private boolean featured;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "cinema_id")
	private Cinema cinema;

	protected Event() {
	}

	public Event(String title, String category, String venue, String city, LocalDateTime startsAt,
			BigDecimal price, String imageUrl, String description, int capacity, boolean featured) {
		this(title, category, venue, city, startsAt, price, imageUrl, description, capacity, featured, null);
	}

	public Event(String title, String category, String venue, String city, LocalDateTime startsAt,
			BigDecimal price, String imageUrl, String description, int capacity, boolean featured, Cinema cinema) {
		this.title = title;
		this.category = category;
		this.venue = venue;
		this.city = city;
		this.startsAt = startsAt;
		this.price = price;
		this.imageUrl = imageUrl;
		this.description = description;
		this.capacity = capacity;
		this.featured = featured;
		this.cinema = cinema;
	}

	public Long getId() {
		return id;
	}

	public String getTitle() {
		return title;
	}

	public String getCategory() {
		return category;
	}

	public String getVenue() {
		return venue;
	}

	public String getCity() {
		return city;
	}

	public LocalDateTime getStartsAt() {
		return startsAt;
	}

	public BigDecimal getPrice() {
		return price;
	}

	public String getImageUrl() {
		return imageUrl;
	}

	public String getDescription() {
		return description;
	}

	public int getCapacity() {
		return capacity;
	}

	public boolean isFeatured() {
		return featured;
	}

	public Cinema getCinema() {
		return cinema;
	}

	void setCinema(Cinema cinema) {
		this.cinema = cinema;
	}
}
