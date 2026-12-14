export type JarvisLanguage = 'hinglish' | 'hindi' | 'english';

export type InteractionMode = 'touch' | 'hands_free';

export type JarvisIntent =
  | 'NONE'
  | 'FLASHLIGHT_ON'
  | 'FLASHLIGHT_OFF'
  | 'OPEN_APP'
  | 'OPEN_SETTINGS'
  | 'OPEN_CAMERA'
  | 'OPEN_GALLERY'
  | 'PREPARE_CALL'
  | 'PREPARE_SMS'
  | 'ADD_REMINDER'
  | 'SHOW_DEVICE_INFO'
  | 'HANDS_FREE_ON'
  | 'HANDS_FREE_OFF'
  | 'CLEAR_HISTORY';

export interface ActionParams {
  targetApp?: string;
  contactName?: string;
  phoneNumber?: string;
  smsBody?: string;
  reminderTitle?: string;
  reminderTime?: string;
}

export interface JarvisResponsePayload {
  reply: string;
  intent: JarvisIntent;
  actionParams: ActionParams;
  model: string;
}

export interface ChatMessage {
  id: string;
  isUser: boolean;
  text: string;
  timestamp: string;
  isOfflineReply: boolean;
  intentBadge?: string;
}

export interface ReminderItem {
  id: string;
  title: string;
  timeLabel: string;
  isDone: boolean;
}

export interface DeviceState {
  batteryLevel: number;
  isCharging: boolean;
  availableRamMb: number;
  totalRamMb: number;
  freeStorageGb: number;
  totalStorageGb: number;
  flashlightSupported: boolean;
  flashlightOn: boolean;
  lastLaunchedApp: string | null;
}

export interface PendingConfirmation {
  type: 'call' | 'sms';
  contactName: string;
  phoneNumber: string;
  smsBody: string;
}

export interface AndroidProjectFile {
  path: string;
  content: string;
  size: number;
}
