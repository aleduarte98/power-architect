# Compilación con Java 24 (Windows, Git Bash)

Versión modificada y no oficial de SQL Power Architect. Los cambios están en `MODIFICACIONES.txt`. Licencia: GPL v3.

## Compilar

Requiere JDK 24. Los scripts usan esta estructura de carpetas:

```
trabajo/
  build.sh  package.sh  installer.sh  MODIFICACIONES.txt   (copiados de esta carpeta)
  src/power-architect/     rama java24-oracle12c
  src/sqlpower-library/    rama java24-oracle12c
```

`bash build.sh all` compila los dos proyectos en `out/`; `bash build.sh arch` recompila solo Architect.

## Empaquetar

Antes de ejecutar `package.sh`, copia los drivers JDBC en `stage/jdbc/` con estos nombres:

| Archivo | Versión usada (Maven Central) |
|---|---|
| `ojdbc11.jar` | `com.oracle.database.jdbc:ojdbc11:23.26.4.0.0` |
| `postgresql.jar` | `org.postgresql:postgresql:42.7.15` |
| `mysql-connector-j.jar` | `com.mysql:mysql-connector-j:9.7.0` |
| `mssql-jdbc.jar` | `com.microsoft.sqlserver:mssql-jdbc:13.6.3.jre11` |
| `hsqldb-1.8.0.9.jar` | incluido en `jdbc_drivers/` |

`package.sh` crea la aplicación en `image/`. `installer.sh` crea el instalador `.exe` y necesita WiX 3.14 en `dl/wix/bin/`.
