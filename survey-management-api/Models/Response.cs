namespace SurveyAPI.Models
{
    public class Response
    {
        public int Id { get; set; }
        public int SurveyId { get; set; }
        public string? ParticipantName { get; set; }
        public string? ParticipantEmail { get; set; }
        public DateTime SubmittedAt { get; set; }

        public Survey? Survey { get; set; }
        public List<Answer> Answers { get; set; } = new();
    }
}