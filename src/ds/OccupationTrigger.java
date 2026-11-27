package ds;

import java.sql.*;
import java.time.LocalTime;
import org.h2.api.Trigger;

/** H2 exécute ce déclencheur dans la transaction qui change la réservation. */
public final class OccupationTrigger implements Trigger {
    @Override
    public void fire(Connection db, Object[] avant, Object[] apres) throws SQLException {
        int id = (Integer) apres[0];
        if (avant != null) {
            try (PreparedStatement p = db.prepareStatement("DELETE FROM Occupation WHERE idReservation=?")) {
                p.setInt(1, id);
                p.executeUpdate();
            }
        }
        if (!"ACTIVE".equals(apres[7])) return;

        // L'ordre des champs correspond à la déclaration de Reservation dans schema.sql.
        int debut = LocalTime.parse(apres[4].toString()).toSecondOfDay() / 60;
        int fin = LocalTime.parse(apres[5].toString()).toSecondOfDay() / 60;
        String sql = "INSERT INTO Occupation(idSalle,jour,minuteJour,idReservation) "
                   + "SELECT ?,?,X,? FROM SYSTEM_RANGE(?,?)";
        try (PreparedStatement p = db.prepareStatement(sql)) {
            p.setObject(1, apres[2]);
            p.setObject(2, apres[3]);
            p.setInt(3, id);
            p.setInt(4, debut);
            p.setInt(5, fin - 1);
            p.executeUpdate();
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                throw new SQLException("CRENEAU_OCCUPE", "45000", e);
            }
            throw e;
        }
    }
}
