// The choices on the Approvals settings: the kinds of control that can need an Admin's approval, and how long a request lasts.
export const APPROVAL_KINDS = [['heating', 'Heating'], ['fans', 'Fans and air purifiers'], ['lights', 'Lights'], ['doors', 'Doors and alarm'], ['other', 'Other devices']];
export const APPROVAL_MINUTES = [10, 30, 60, 120];
export const minutesText = (m) => (m % 60 === 0 ? `${m / 60} h` : `${m} min`);
