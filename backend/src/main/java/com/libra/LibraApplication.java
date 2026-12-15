package com.libra;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class LibraApplication {

	public static void main(String[] args) {
		// Prevent JDK 24-26 post-quantum ML-KEM TLS ClientHello failures against Atlas shard proxies
		if (System.getProperty("jdk.tls.namedGroups") == null) {
			System.setProperty("jdk.tls.namedGroups", "x25519,secp256r1,secp384r1");
		}
		SpringApplication.run(LibraApplication.class, args);
	}

}
