package cl.duoc.digitalfix.notify.api;

import cl.duoc.digitalfix.notify.dispatch.DispatchService;
import cl.duoc.digitalfix.notify.dispatch.DispatchTicket;
import cl.duoc.digitalfix.notify.messaging.ActivityLog;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collection;
import java.util.List;

/** Consulta interna (no expuesta por el BFF): ultimos resultados de consumo y tickets. */
@RestController
@RequestMapping("/api/notify")
public class ActivityController {

    private final ActivityLog activity;
    private final DispatchService dispatchService;

    public ActivityController(ActivityLog activity, DispatchService dispatchService) {
        this.activity = activity;
        this.dispatchService = dispatchService;
    }

    @GetMapping("/activity")
    public List<ActivityLog.Entry> activity(@RequestParam(defaultValue = "50") int limit) {
        return activity.latest(Math.min(limit, 200));
    }

    @GetMapping("/tickets")
    public Collection<DispatchTicket> tickets() {
        return dispatchService.all();
    }
}
