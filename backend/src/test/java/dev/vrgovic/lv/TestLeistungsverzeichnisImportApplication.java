package dev.vrgovic.lv;

import org.springframework.boot.SpringApplication;

public class TestLeistungsverzeichnisImportApplication {

  public static void main(String[] args) {
    SpringApplication.from(LeistungsverzeichnisImportApplication::main)
        .with(TestcontainersConfiguration.class)
        .run(args);
  }
}
