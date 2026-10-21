package com.compadres;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

@SpringBootApplication
@EnableCaching
public class CompadresApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(CompadresApiApplication.class, args);
	}

}
