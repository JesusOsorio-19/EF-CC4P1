package utils;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;

public class Config {
    private static Properties properties = new Properties();
    
    // Bloque estático: se ejecuta una sola vez al iniciar la app
    static {
        try {
            // Carga el archivo que definiste en tu estructura
            properties.load(new FileInputStream("config/nodes.properties"));
            System.out.println("Configuración cargada correctamente desde nodes.properties");
        } catch (IOException e) {
            System.err.println("No se pudo leer config/nodes.properties");
            e.printStackTrace();
            System.exit(1); // Si no hay config, el sistema no debe arrancar
        }
    }

    public static String get(String key) {
        return properties.getProperty(key);
    }

    public static int getInt(String key) {
        return Integer.parseInt(properties.getProperty(key));
    }

    public static double getDouble(String key) {
        return Double.parseDouble(properties.getProperty(key));
    }
}