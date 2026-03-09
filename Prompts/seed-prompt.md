Populate all SQLite databases with realistic seed data covering 10 products
across different categories and sellers.

## Requirements

Seed the following domains with consistent, cross-referenced data using a Spring Boot
`CommandLineRunner` or a standalone Java main class with JDBC:

**Products** (10 items across at least 5 different categories)
- Vary condition: NEW, USED, REFURBISHED (use the exact enum values defined in the JPA Entity)
- Include realistic titles, descriptions, image URLs, and stock levels

**Sellers** (at least 4 different sellers)
- Different reputation levels: NEW, GOOD, EXCELLENT (matching the Seller entity enum)
- Realistic names, locations, and registration dates

**Pricing** (one entry per product)
- Original price and discounted price where applicable
- Currency: USD
- At least 3 products with active promotions

**Shipping** (one entry per product)
- Mix of: FREE, PAID, PICKUP_ONLY (matching the ShippingType enum)
- Realistic costs, estimated delivery days, and available methods

**Reviews** (2–4 reviews per product, total ~30 reviews)
- Ratings from 1 to 5 stars
- Realistic comment text per product category
- Different reviewer usernames and dates

## Constraints
- All foreign keys must be consistent across the 5 SQLite DBs
- Dates must be realistic (within the last 2 years), use `LocalDate` / `LocalDateTime`
- Do not use placeholder text like "lorem ipsum" or "test product"
- Use real product names, brands, and categories (electronics, clothing,
  home, sports, books, etc.)
- Save seed script to `/src/main/java/com/company/bff/config/DataSeeder.java`
  as a Spring `@Component` implementing `CommandLineRunner`, activated only
  when the Spring profile `seed` is active (`@Profile("seed")`)
- Run the seeder with `./mvnw spring-boot:run -Dspring-boot.run.profiles=seed`
  and confirm all records were inserted successfully by logging row counts per DB
