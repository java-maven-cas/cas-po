package ph.com.guanzongroup.cas.po.validator;

import ph.com.guanzongroup.appdriver.iface.GValidator;

public class POCancellationValidatorFactory {

    public static GValidator make(String industryId) {
        switch (industryId) {
            case "07": //Guanzon Services Office
            case "08": //Main Office
            case "09": //General Purchases
            case "10": //Engineering
                return new POCancellation_General();
            case "00": //Mobile Phone
            case "01": //Motorcycle
            case "02": //Vehicle
            case "05":
            case "06":
            case "03": //Monarch
            case "04": //Los Pedritos
            case "11": //Appliances
                return new POCancellationValidator();
            default: //cas-purchasing returned null (NullPointerException later)
                return new POCancellation_General();
        }
        
    }

}
