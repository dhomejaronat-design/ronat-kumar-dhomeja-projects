namespace SurveyAPI.Models
{
    public class Survey
    {
        public int Id { get; set; }
        public string Title { get; set; } = "";
        public string? Description { get; set; }
        public int ResearcherId { get; set; }
        public DateTime CreatedAt { get; set; }

        public Researcher? Researcher { get; set; }
        public List<Question> Questions { get; set; } = new();
        public List<Response> Responses { get; set; } = new();
    }
}