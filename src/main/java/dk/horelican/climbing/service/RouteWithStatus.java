package dk.horelican.climbing.service;

import dk.horelican.climbing.model.Route;
import dk.horelican.climbing.model.RouteStatus;

/** A route in the list, with the current user's status on it. */
public record RouteWithStatus(Route route, RouteStatus myStatus)
{
}
