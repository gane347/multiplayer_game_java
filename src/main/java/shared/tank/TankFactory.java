package shared.tank;

import java.util.List;

public interface TankFactory {

    Tank createTank(String type);

    List<String> getTankTypes();
}
