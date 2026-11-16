import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Copies every table of the MySQL schema from an H2 database with the same layout
 * (db/uat/schema-h2.sql). Target tables are emptied first. Run with -Duser.timezone=UTC
 * so DATETIME values are copied as-is.
 *
 * Usage: H2ToMySql <h2-url> <mysql-url> <mysql-user> <mysql-password>
 */
public class H2ToMySql {

    private static final int BATCH = 5000;

    public static void main(String[] args) throws Exception {
        if (args.length != 4) {
            System.err.println("usage: H2ToMySql <h2-url> <mysql-url> <mysql-user> <mysql-password>");
            System.exit(2);
        }
        long start = System.currentTimeMillis();
        try (Connection h2 = DriverManager.getConnection(args[0], "sa", "");
             Connection my = DriverManager.getConnection(args[1], args[2], args[3])) {
            try (Statement s = my.createStatement()) {
                s.execute("SET FOREIGN_KEY_CHECKS = 0");
                s.execute("SET UNIQUE_CHECKS = 0");
            }
            my.setAutoCommit(false);
            long total = 0;
            for (String table : tables(my)) {
                total += copy(h2, my, table);
            }
            try (Statement s = my.createStatement()) {
                s.execute("SET UNIQUE_CHECKS = 1");
                s.execute("SET FOREIGN_KEY_CHECKS = 1");
            }
            System.out.printf("Copied %,d rows in %d s%n", total, (System.currentTimeMillis() - start) / 1000);
        }
    }

    private static List<String> tables(Connection my) throws SQLException {
        List<String> names = new ArrayList<>();
        try (ResultSet rs = my.getMetaData().getTables(my.getCatalog(), null, "%", new String[] {"TABLE"})) {
            while (rs.next()) {
                names.add(rs.getString("TABLE_NAME").toUpperCase(Locale.ROOT));
            }
        }
        return names;
    }

    private static long copy(Connection h2, Connection my, String table) throws SQLException {
        List<String> columns = new ArrayList<>();
        List<Integer> types = new ArrayList<>();
        DatabaseMetaData md = my.getMetaData();
        try (ResultSet rs = md.getColumns(my.getCatalog(), null, table.toLowerCase(Locale.ROOT), "%")) {
            while (rs.next()) {
                columns.add(rs.getString("COLUMN_NAME").toUpperCase(Locale.ROOT));
                types.add(rs.getInt("DATA_TYPE"));
            }
        }
        String list = String.join(", ", columns);
        StringBuilder marks = new StringBuilder();
        for (int i = 0; i < columns.size(); i++) {
            marks.append(i == 0 ? "?" : ", ?");
        }

        try (Statement s = my.createStatement()) {
            s.execute("DELETE FROM " + table);
        }
        long rows = 0;
        long t0 = System.currentTimeMillis();
        try (Statement read = h2.createStatement();
             ResultSet rs = read.executeQuery("SELECT " + list + " FROM " + table);
             PreparedStatement write = my.prepareStatement(
                     "INSERT INTO " + table + " (" + list + ") VALUES (" + marks + ")")) {
            while (rs.next()) {
                for (int i = 0; i < columns.size(); i++) {
                    int type = types.get(i);
                    Object v = (type == Types.LONGVARCHAR || type == Types.CLOB)
                            ? rs.getString(i + 1) : rs.getObject(i + 1);
                    if (v == null) {
                        write.setNull(i + 1, type);
                    } else {
                        write.setObject(i + 1, v);
                    }
                }
                write.addBatch();
                if (++rows % BATCH == 0) {
                    write.executeBatch();
                    my.commit();
                }
            }
            write.executeBatch();
            my.commit();
        }
        System.out.printf("  %-18s %,10d rows  %5.1f s%n", table, rows, (System.currentTimeMillis() - t0) / 1000.0);
        return rows;
    }
}
