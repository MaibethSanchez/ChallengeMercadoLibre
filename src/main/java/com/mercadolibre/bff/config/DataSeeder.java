package com.mercadolibre.bff.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * Populates all five SQLite databases with realistic seed data.
 * Activated only when the Spring profile "seed" is active.
 * Run with: mvn spring-boot:run -Dspring-boot.run.profiles=seed
 */
@Component
@Profile("seed")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private static final String NOW = "2026-03-09T10:00:00Z";

    private final JdbcTemplate products;
    private final JdbcTemplate pricing;
    private final JdbcTemplate sellers;
    private final JdbcTemplate shipping;
    private final JdbcTemplate reviews;

    public DataSeeder(
            @Qualifier("productDataSource")  final DataSource productDs,
            @Qualifier("pricingDataSource")  final DataSource pricingDs,
            @Qualifier("sellerDataSource")   final DataSource sellerDs,
            @Qualifier("shippingDataSource") final DataSource shippingDs,
            @Qualifier("reviewDataSource")   final DataSource reviewDs) {
        this.products = new JdbcTemplate(productDs);
        this.pricing  = new JdbcTemplate(pricingDs);
        this.sellers  = new JdbcTemplate(sellerDs);
        this.shipping = new JdbcTemplate(shippingDs);
        this.reviews  = new JdbcTemplate(reviewDs);
    }

    @Override
    public void run(final String... args) {
        log.info("=== DataSeeder: starting population of all 5 databases ===");
        seedSellers();
        seedProducts();
        seedPricing();
        seedShipping();
        seedReviews();
        logRowCounts();
        log.info("=== DataSeeder: completed successfully ===");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SELLERS  (sellers.db)
    // ─────────────────────────────────────────────────────────────────────────

    private void seedSellers() {
        log.info("Seeding sellers...");
        // BCrypt hash of "password123" with cost 10
        final String hash = "$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhe";

        insertSeller("seller-001", "techzone@mercadolibre.com",  hash, "TechZone Argentina", "PLATINUM", 98.7, 15240);
        insertSeller("seller-002", "sportsfit@mercadolibre.com", hash, "SportsFit Store",    "GOLD",     95.2,  8730);
        insertSeller("seller-003", "librodigital@mercadolibre.com", hash, "LibroDigital",   "SILVER",   91.0,  3120);
        insertSeller("seller-004", "homemasters@mercadolibre.com",  hash, "HomeMasters",    "BRONZE",   87.5,  1450);
        insertSeller("seller-005", "vintagetech@mercadolibre.com",  hash, "VintageTech",    "NEW",      83.3,   210);
    }

    private void insertSeller(final String sellerId, final String email, final String hash,
                               final String displayName, final String reputation,
                               final double positiveRating, final int totalSales) {
        sellers.update(
                "INSERT OR IGNORE INTO sellers "
                        + "(seller_id, email, password_hash, display_name, reputation_level, "
                        + " positive_rating_percent, total_sales, created_at, updated_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?)",
                sellerId, email, hash, displayName, reputation,
                positiveRating, totalSales, NOW, NOW);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PRODUCTS  (products.db)
    // ─────────────────────────────────────────────────────────────────────────

    private void seedProducts() {
        log.info("Seeding products...");

        // Electronics
        insertProduct("MLI-001", "seller-001", "Apple iPhone 15 Pro 256GB Titanio Natural",
                "Celulares y Smartphones", "NEW", "ACTIVE", 45);
        insertProduct("MLI-002", "seller-001", "Samsung Galaxy S24 Ultra 512GB Negro Titanio",
                "Celulares y Smartphones", "NEW", "ACTIVE", 30);
        insertProduct("MLI-003", "seller-001", "Sony WH-1000XM5 Auriculares Inalámbricos Noise Cancelling",
                "Electrónica y Audio", "NEW", "ACTIVE", 60);
        insertProduct("MLI-004", "seller-001", "Apple MacBook Air M3 13\" 8GB 256GB Space Gray",
                "Computación", "NEW", "ACTIVE", 18);

        // Clothing & Sports
        insertProduct("MLI-005", "seller-002", "Nike Air Max 270 Zapatillas Hombre Talle 42",
                "Calzado Deportivo", "NEW", "ACTIVE", 120);
        insertProduct("MLI-006", "seller-002", "Adidas Ultraboost 22 Running Mujer Blanco Talle 38",
                "Calzado Deportivo", "NEW", "ACTIVE", 85);
        insertProduct("MLI-007", "seller-002", "Colchoneta Yoga Mat TPE Profesional 6mm Antideslizante",
                "Deportes y Fitness", "NEW", "ACTIVE", 200);

        // Books / Digital
        insertProduct("MLI-008", "seller-003", "Kindle Paperwhite 11va Generación 8GB Wifi Negra",
                "Libros y Revistas", "NEW", "ACTIVE", 75);

        // Home
        insertProduct("MLI-009", "seller-004", "Olla a Presión Eléctrica Instant Pot Duo 7-en-1 6L",
                "Electrodomésticos", "NEW", "ACTIVE", 40);
        insertProduct("MLI-010", "seller-004", "Taladro Percutor Bosch GSB 550 500W con Maletín",
                "Herramientas y Construcción", "USED", "ACTIVE", 12);

        seedProductAttributes();
        seedProductImages();
    }

    private void insertProduct(final String itemId, final String sellerId, final String title,
                                final String category, final String condition,
                                final String status, final int stock) {
        products.update(
                "INSERT OR IGNORE INTO products "
                        + "(item_id, seller_id, title, category, condition, status, stock, created_at, updated_at) "
                        + "VALUES (?,?,?,?,?,?,?,?,?)",
                itemId, sellerId, title, category, condition, status, stock, NOW, NOW);
    }

    private void seedProductAttributes() {
        products.update("DELETE FROM product_attributes");
        // MLI-001 iPhone
        insertAttr("MLI-001", "Marca", "Apple");
        insertAttr("MLI-001", "Modelo", "iPhone 15 Pro");
        insertAttr("MLI-001", "Almacenamiento", "256GB");
        insertAttr("MLI-001", "Color", "Titanio Natural");
        insertAttr("MLI-001", "Sistema Operativo", "iOS 17");

        // MLI-002 Samsung
        insertAttr("MLI-002", "Marca", "Samsung");
        insertAttr("MLI-002", "Modelo", "Galaxy S24 Ultra");
        insertAttr("MLI-002", "Almacenamiento", "512GB");
        insertAttr("MLI-002", "Color", "Negro Titanio");
        insertAttr("MLI-002", "Cámara Principal", "200MP");

        // MLI-003 Sony
        insertAttr("MLI-003", "Marca", "Sony");
        insertAttr("MLI-003", "Modelo", "WH-1000XM5");
        insertAttr("MLI-003", "Tipo de Conexión", "Bluetooth 5.2");
        insertAttr("MLI-003", "Autonomía de Batería", "30 horas");

        // MLI-004 MacBook
        insertAttr("MLI-004", "Marca", "Apple");
        insertAttr("MLI-004", "Procesador", "Apple M3");
        insertAttr("MLI-004", "RAM", "8GB");
        insertAttr("MLI-004", "Almacenamiento", "256GB SSD");
        insertAttr("MLI-004", "Pantalla", "13.6 pulgadas Liquid Retina");

        // MLI-005 Nike
        insertAttr("MLI-005", "Marca", "Nike");
        insertAttr("MLI-005", "Modelo", "Air Max 270");
        insertAttr("MLI-005", "Talle", "42");
        insertAttr("MLI-005", "Material", "Mesh transpirable");

        // MLI-006 Adidas
        insertAttr("MLI-006", "Marca", "Adidas");
        insertAttr("MLI-006", "Modelo", "Ultraboost 22");
        insertAttr("MLI-006", "Talle", "38");
        insertAttr("MLI-006", "Tecnología", "Boost");

        // MLI-007 Yoga Mat
        insertAttr("MLI-007", "Material", "TPE");
        insertAttr("MLI-007", "Grosor", "6mm");
        insertAttr("MLI-007", "Dimensiones", "183cm x 61cm");

        // MLI-008 Kindle
        insertAttr("MLI-008", "Marca", "Amazon");
        insertAttr("MLI-008", "Generación", "11va");
        insertAttr("MLI-008", "Almacenamiento", "8GB");
        insertAttr("MLI-008", "Pantalla", "6.8 pulgadas 300ppi");

        // MLI-009 Instant Pot
        insertAttr("MLI-009", "Marca", "Instant Pot");
        insertAttr("MLI-009", "Modelo", "Duo 7-en-1");
        insertAttr("MLI-009", "Capacidad", "6 litros");
        insertAttr("MLI-009", "Potencia", "1000W");

        // MLI-010 Bosch Drill
        insertAttr("MLI-010", "Marca", "Bosch");
        insertAttr("MLI-010", "Modelo", "GSB 550");
        insertAttr("MLI-010", "Potencia", "500W");
        insertAttr("MLI-010", "Velocidad Máxima", "3000 RPM");
    }

    private void insertAttr(final String itemId, final String name, final String value) {
        products.update(
                "INSERT INTO product_attributes (item_id, name, value) VALUES (?,?,?)",
                itemId, name, value);
    }

    private void seedProductImages() {
        insertImage("IMG-001-A", "MLI-001", "https://http2.mlstatic.com/D_NQ_NP_iphone15pro-front.jpg",     1, 0);
        insertImage("IMG-001-B", "MLI-001", "https://http2.mlstatic.com/D_NQ_NP_iphone15pro-back.jpg",      0, 1);
        insertImage("IMG-001-C", "MLI-001", "https://http2.mlstatic.com/D_NQ_NP_iphone15pro-side.jpg",      0, 2);

        insertImage("IMG-002-A", "MLI-002", "https://http2.mlstatic.com/D_NQ_NP_s24ultra-front.jpg",        1, 0);
        insertImage("IMG-002-B", "MLI-002", "https://http2.mlstatic.com/D_NQ_NP_s24ultra-detail.jpg",       0, 1);

        insertImage("IMG-003-A", "MLI-003", "https://http2.mlstatic.com/D_NQ_NP_wh1000xm5-main.jpg",       1, 0);
        insertImage("IMG-003-B", "MLI-003", "https://http2.mlstatic.com/D_NQ_NP_wh1000xm5-case.jpg",       0, 1);

        insertImage("IMG-004-A", "MLI-004", "https://http2.mlstatic.com/D_NQ_NP_macbookair-m3-open.jpg",   1, 0);
        insertImage("IMG-004-B", "MLI-004", "https://http2.mlstatic.com/D_NQ_NP_macbookair-m3-closed.jpg", 0, 1);

        insertImage("IMG-005-A", "MLI-005", "https://http2.mlstatic.com/D_NQ_NP_airmax270-lateral.jpg",    1, 0);
        insertImage("IMG-005-B", "MLI-005", "https://http2.mlstatic.com/D_NQ_NP_airmax270-sole.jpg",       0, 1);

        insertImage("IMG-006-A", "MLI-006", "https://http2.mlstatic.com/D_NQ_NP_ultraboost22-side.jpg",    1, 0);

        insertImage("IMG-007-A", "MLI-007", "https://http2.mlstatic.com/D_NQ_NP_yogamat-tpe-top.jpg",      1, 0);
        insertImage("IMG-007-B", "MLI-007", "https://http2.mlstatic.com/D_NQ_NP_yogamat-tpe-rolled.jpg",   0, 1);

        insertImage("IMG-008-A", "MLI-008", "https://http2.mlstatic.com/D_NQ_NP_kindle-pw11-front.jpg",    1, 0);

        insertImage("IMG-009-A", "MLI-009", "https://http2.mlstatic.com/D_NQ_NP_instantpot-duo6l.jpg",     1, 0);
        insertImage("IMG-009-B", "MLI-009", "https://http2.mlstatic.com/D_NQ_NP_instantpot-open.jpg",      0, 1);

        insertImage("IMG-010-A", "MLI-010", "https://http2.mlstatic.com/D_NQ_NP_bosch-gsb550-main.jpg",    1, 0);
        insertImage("IMG-010-B", "MLI-010", "https://http2.mlstatic.com/D_NQ_NP_bosch-gsb550-kit.jpg",     0, 1);
    }

    private void insertImage(final String imageId, final String itemId,
                              final String url, final int isPrimary, final int sortOrder) {
        products.update(
                "INSERT OR IGNORE INTO product_images (image_id, item_id, url, is_primary, sort_order) "
                        + "VALUES (?,?,?,?,?)",
                imageId, itemId, url, isPrimary, sortOrder);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PRICING  (pricing.db)
    // ─────────────────────────────────────────────────────────────────────────

    private void seedPricing() {
        log.info("Seeding pricing...");

        // item_id, original_price, sale_price, currency, discount_percentage
        insertPricing("MLI-001", 1_899_999.0, 1_649_999.0, "CLP", 13.16);
        insertPricing("MLI-002", 2_099_999.0, 1_799_999.0, "CLP", 14.29);
        insertPricing("MLI-003",   449_999.0,   379_999.0, "CLP", 15.56);
        insertPricing("MLI-004", 2_299_999.0, 2_099_999.0, "CLP",  8.70);
        insertPricing("MLI-005",   179_999.0,   149_999.0, "CLP", 16.67);
        insertPricing("MLI-006",   159_999.0,   139_999.0, "CLP", 12.50);
        insertPricing("MLI-007",    29_999.0,    24_999.0, "CLP", 16.67);
        insertPricing("MLI-008",   119_999.0,   109_999.0, "CLP",  8.33);
        insertPricing("MLI-009",   149_999.0,   129_999.0, "CLP", 13.33);
        insertPricing("MLI-010",    49_999.0,    39_999.0, "CLP", 20.00);

        seedInstallments();
    }

    private void insertPricing(final String itemId, final double originalPrice,
                                final double salePrice, final String currency,
                                final double discountPct) {
        pricing.update(
                "INSERT OR IGNORE INTO pricing "
                        + "(item_id, original_price, sale_price, currency, discount_percentage, updated_at) "
                        + "VALUES (?,?,?,?,?,?)",
                itemId, originalPrice, salePrice, currency, discountPct, NOW);
    }

    private void seedInstallments() {
        pricing.update("DELETE FROM installments");
        // One installment plan per item (best interest-free option available).
        // InstallmentRepository.findByItemId returns Optional<InstallmentEntity>
        // and throws NonUniqueResultException when multiple rows exist per item_id.
        insertInstallment("MLI-001", 12, 137499.92, 0);
        insertInstallment("MLI-002", 12, 149999.92, 0);
        insertInstallment("MLI-003",  6,  63333.17, 0);
        insertInstallment("MLI-004", 12, 174999.92, 0);
        insertInstallment("MLI-005",  6,  24999.83, 0);
        insertInstallment("MLI-006",  6,  23333.17, 0);
        insertInstallment("MLI-008",  6,  18333.17, 0);
        insertInstallment("MLI-009",  6,  21666.50, 0);
        insertInstallment("MLI-007",  3,   8333.00, 0);
        insertInstallment("MLI-010",  3,  13333.00, 0);
    }

    private void insertInstallment(final String itemId, final int quantity,
                                   final double amount, final int hasInterest) {
        pricing.update(
                "INSERT INTO installments (item_id, quantity, amount, has_interest) VALUES (?,?,?,?)",
                itemId, quantity, amount, hasInterest);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SHIPPING  (shipping.db)
    // ─────────────────────────────────────────────────────────────────────────

    private void seedShipping() {
        log.info("Seeding shipping...");

        // Premium electronics — free, next-day
        insertShippingOption("MLI-001", 1, 1);
        insertShippingMethod("SHM-001-A", "MLI-001", "Mercado Envíos Full",       0.0);
        insertShippingMethod("SHM-001-B", "MLI-001", "Entrega el mismo día",      0.0);

        insertShippingOption("MLI-002", 1, 1);
        insertShippingMethod("SHM-002-A", "MLI-002", "Mercado Envíos Full",       0.0);

        insertShippingOption("MLI-003", 1, 2);
        insertShippingMethod("SHM-003-A", "MLI-003", "Mercado Envíos Full",       0.0);
        insertShippingMethod("SHM-003-B", "MLI-003", "Retiro en punto de entrega", 0.0);

        insertShippingOption("MLI-004", 1, 1);
        insertShippingMethod("SHM-004-A", "MLI-004", "Mercado Envíos Full",       0.0);
        insertShippingMethod("SHM-004-B", "MLI-004", "Entrega el mismo día",      0.0);

        // Clothing / sports — free standard shipping
        insertShippingOption("MLI-005", 1, 3);
        insertShippingMethod("SHM-005-A", "MLI-005", "Mercado Envíos",            0.0);
        insertShippingMethod("SHM-005-B", "MLI-005", "Correo Argentino",          0.0);

        insertShippingOption("MLI-006", 1, 3);
        insertShippingMethod("SHM-006-A", "MLI-006", "Mercado Envíos",            0.0);

        insertShippingOption("MLI-007", 1, 5);
        insertShippingMethod("SHM-007-A", "MLI-007", "Mercado Envíos",            0.0);
        insertShippingMethod("SHM-007-B", "MLI-007", "Correo Argentino",       1200.0);

        // Kindle — free
        insertShippingOption("MLI-008", 1, 2);
        insertShippingMethod("SHM-008-A", "MLI-008", "Mercado Envíos Full",       0.0);

        // Home appliance — paid shipping
        insertShippingOption("MLI-009", 0, 7);
        insertShippingMethod("SHM-009-A", "MLI-009", "Mercado Envíos",         3500.0);
        insertShippingMethod("SHM-009-B", "MLI-009", "Flete Particular",       4800.0);

        // Used power tool — paid
        insertShippingOption("MLI-010", 0, 10);
        insertShippingMethod("SHM-010-A", "MLI-010", "Correo Argentino",       2200.0);
        insertShippingMethod("SHM-010-B", "MLI-010", "Retiro en domicilio",       0.0);
    }

    private void insertShippingOption(final String itemId, final int isFree,
                                      final int estimatedDays) {
        shipping.update(
                "INSERT OR IGNORE INTO shipping_options (item_id, is_free, estimated_delivery_days) "
                        + "VALUES (?,?,?)",
                itemId, isFree, estimatedDays);
    }

    private void insertShippingMethod(final String methodId, final String itemId,
                                      final String name, final double cost) {
        shipping.update(
                "INSERT OR IGNORE INTO shipping_methods (method_id, item_id, name, cost) "
                        + "VALUES (?,?,?,?)",
                methodId, itemId, name, cost);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // REVIEWS  (reviews.db)
    // ─────────────────────────────────────────────────────────────────────────

    private void seedReviews() {
        log.info("Seeding reviews...");

        // MLI-001 iPhone 15 Pro — 4 reviews
        insertReview("RVW-001", "MLI-001", 5, "Excelente teléfono, la cámara es increíble. Vale cada peso.", "comprador_tech_42");
        insertReview("RVW-002", "MLI-001", 5, "Llegó perfectamente embalado. El rendimiento es impresionante.", "gadget_lover_99");
        insertReview("RVW-003", "MLI-001", 4, "Muy buen producto. Solo le falta mejor autonomía de batería.", "usuario_apple_fan");
        insertReview("RVW-004", "MLI-001", 3, "El producto está bien pero el precio me parece elevado para lo que ofrece.", "comprador_critico");

        // MLI-002 Samsung Galaxy S24 Ultra — 3 reviews
        insertReview("RVW-005", "MLI-002", 5, "La S Pen incluida es genial para trabajar. Pantalla espectacular.", "s24ultra_user");
        insertReview("RVW-006", "MLI-002", 4, "Muy buen teléfono Android, mejor que el iPhone en varias cosas.", "android_forever");
        insertReview("RVW-007", "MLI-002", 2, "Me llegó con un rasguño en la pantalla. El envío fue descuidado.", "comprador_decepcionado");

        // MLI-003 Sony WH-1000XM5 — 4 reviews
        insertReview("RVW-008", "MLI-003", 5, "La cancelación de ruido es de otro nivel. Ideal para viajes.", "audiofilo_arg");
        insertReview("RVW-009", "MLI-003", 5, "Uso estos auriculares 8 horas por día trabajando desde casa. Perfectos.", "remote_worker_ba");
        insertReview("RVW-010", "MLI-003", 4, "Muy cómodos y con excelente sonido. Solo me faltó que incluyan cable USB-C.", "musica_lover");
        insertReview("RVW-011", "MLI-003", 3, "Buenos auriculares pero el micrófono para llamadas podría mejorar.", "call_center_pro");

        // MLI-004 MacBook Air M3 — 3 reviews
        insertReview("RVW-012", "MLI-004", 5, "La mejor laptop que tuve. El chip M3 vuela. Batería dura todo el día.", "dev_argentina");
        insertReview("RVW-013", "MLI-004", 5, "Ultra liviana y silenciosa. Ideal para diseño gráfico.", "diseñadora_digital");
        insertReview("RVW-014", "MLI-004", 4, "Excelente máquina. Solo 8GB de RAM se queda corto para virtualización.", "sysadmin_ba");

        // MLI-005 Nike Air Max 270 — 3 reviews
        insertReview("RVW-015", "MLI-005", 5, "Muy cómodas para el día a día. El amortiguador de aire es notable.", "runner_casual");
        insertReview("RVW-016", "MLI-005", 4, "Buena calidad, llegaron rápido y bien embaladas. Talle perfecto.", "zapatillas_fan");
        insertReview("RVW-017", "MLI-005", 3, "Son lindas pero el precio no refleja la comodidad a largo plazo.", "comprador_picky");

        // MLI-006 Adidas Ultraboost 22 — 2 reviews
        insertReview("RVW-018", "MLI-006", 5, "Las mejores zapatillas para correr que probé en mi vida. 10/10.", "maratonista_ba");
        insertReview("RVW-019", "MLI-006", 4, "Muy cómodas y resistentes. Perfectas para running y gym.", "fitness_lover_22");

        // MLI-007 Yoga Mat — 3 reviews
        insertReview("RVW-020", "MLI-007", 5, "Excelente colchoneta, agarra perfectamente el piso. No resbala nada.", "yoga_teacher");
        insertReview("RVW-021", "MLI-007", 4, "Buen grosor para ejercicios de impacto. Llegó bien enrollada.", "home_gym_user");
        insertReview("RVW-022", "MLI-007", 4, "Muy buena calidad para el precio. La uso para pilates y yoga.", "pilates_fan");

        // MLI-008 Kindle Paperwhite — 2 reviews
        insertReview("RVW-023", "MLI-008", 5, "La pantalla es increíble para leer bajo el sol. Muy liviana.", "bookworm_arg");
        insertReview("RVW-024", "MLI-008", 5, "Tengo más de 300 libros cargados y funciona perfecto. La recomiendo.", "lector_voraz");

        // MLI-009 Instant Pot — 3 reviews
        insertReview("RVW-025", "MLI-009", 5, "Cambió mi cocina. El modo slow cooker y a presión son fantásticos.", "chef_casero");
        insertReview("RVW-026", "MLI-009", 4, "Muy versátil. Las instrucciones en español son un poco confusas.", "ama_de_casa_pro");
        insertReview("RVW-027", "MLI-009", 3, "Bien pero la olla interior tiene recubrimiento muy fino.", "cocinero_exigente");

        // MLI-010 Bosch Drill — 2 reviews
        insertReview("RVW-028", "MLI-010", 4, "Excelente taladro para uso doméstico y semi-profesional.", "constructor_diy");
        insertReview("RVW-029", "MLI-010", 3, "Funciona bien aunque viene de segunda mano. Tal como lo describió el vendedor.", "comprador_honesto");
    }

    private void insertReview(final String reviewId, final String itemId,
                               final int rating, final String comment,
                               final String buyerAlias) {
        reviews.update(
                "INSERT OR IGNORE INTO reviews (review_id, item_id, rating, comment, buyer_alias, created_at) "
                        + "VALUES (?,?,?,?,?,?)",
                reviewId, itemId, rating, comment, buyerAlias, NOW);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // POST-SEED LOG
    // ─────────────────────────────────────────────────────────────────────────

    private void logRowCounts() {
        log.info("── Row counts after seeding ──────────────────────────────────");
        log.info("  sellers:            {}", count(sellers, "sellers"));
        log.info("  products:           {}", count(products, "products"));
        log.info("  product_attributes: {}", count(products, "product_attributes"));
        log.info("  product_images:     {}", count(products, "product_images"));
        log.info("  pricing:            {}", count(pricing, "pricing"));
        log.info("  installments:       {}", count(pricing, "installments"));
        log.info("  shipping_options:   {}", count(shipping, "shipping_options"));
        log.info("  shipping_methods:   {}", count(shipping, "shipping_methods"));
        log.info("  reviews:            {}", count(reviews, "reviews"));
        log.info("──────────────────────────────────────────────────────────────");
    }

    private int count(final JdbcTemplate tpl, final String table) {
        final Integer result = tpl.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
        return result != null ? result : 0;
    }
}
