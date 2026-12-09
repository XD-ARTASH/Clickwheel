package com.clickwheel.player

import android.service.notification.NotificationListenerService

/**
 * Does nothing by itself. Android only lets an app see and control other apps'
 * music if the user has switched on "notification access" for a service like this.
 */
class MediaListenerService : NotificationListenerService()
