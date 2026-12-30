-- VibeCheck tables, for reference. The app creates these by itself on its first start.

CREATE TABLE `users` (
  `user_id` int NOT NULL AUTO_INCREMENT,
  `email` varchar(255) NOT NULL UNIQUE,
  `name` varchar(255) NOT NULL,
  `password` varchar(255) NOT NULL,
  `role` varchar(255) NOT NULL,
  PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `events` (
  `event_id` int NOT NULL AUTO_INCREMENT,
  `category` varchar(255) NOT NULL,
  `description` text NOT NULL,
  `event_date` date NOT NULL,
  `image_url` varchar(255) NOT NULL,
  `organizer_id` int NOT NULL,
  `regular_available` int NOT NULL,
  `regular_capacity` int NOT NULL,
  `regular_price` double NOT NULL,
  `title` varchar(255) NOT NULL,
  `venue` varchar(255) NOT NULL,
  `vip_available` int DEFAULT NULL,
  `vip_capacity` int DEFAULT NULL,
  `vip_price` double DEFAULT NULL,
  PRIMARY KEY (`event_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `tickets` (
  `ticket_id` int NOT NULL AUTO_INCREMENT,
  `check_in_status` varchar(255) NOT NULL,
  `event_id` int NOT NULL,
  `face_price` double DEFAULT NULL,
  `is_for_resale` tinyint(1) DEFAULT '0',
  `qr_code` varchar(255) NOT NULL UNIQUE,
  `resale_price` double DEFAULT NULL,
  `tier_name` varchar(255) NOT NULL,
  `user_id` int NOT NULL,
  PRIMARY KEY (`ticket_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `payments` (
  `payment_id` int NOT NULL AUTO_INCREMENT,
  `amount` double NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `event_id` int NOT NULL,
  `event_title` varchar(255) NOT NULL,
  `method` varchar(255) NOT NULL,
  `reference` varchar(255) NOT NULL UNIQUE,
  `status` varchar(255) NOT NULL,
  `ticket_id` int DEFAULT NULL,
  `tier_name` varchar(255) NOT NULL,
  `type` varchar(255) NOT NULL,
  `user_id` int NOT NULL,
  PRIMARY KEY (`payment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
