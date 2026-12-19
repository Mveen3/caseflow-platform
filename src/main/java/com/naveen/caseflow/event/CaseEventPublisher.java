package com.naveen.caseflow.event;

public interface CaseEventPublisher {

    void publish(CaseLifecycleEvent event);
}
